package com.aura.audio

import android.content.Context
import android.media.*
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Bounded local-file fast path. Unsupported codec output, partial tails or late renders are misses. */
internal object StereoOverlap {
  data class Clip(val file: File,val startMs: Long,val plan: AutoMixPlan,val from:String,val to:String)
  private data class Pcm(val rate:Int,val data:ShortArray)

  private suspend fun decode(ctx:Context, uri:Uri, start:Long, length:Long,deadline:Long):Pcm? {
    if(uri.scheme !in listOf("content","file") || length !in 1..14_000) return null
    val ex=MediaExtractor(); var codec:MediaCodec?=null
    try {
      ex.setDataSource(ctx,uri,null)
      val idx=(0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/")==true } ?: return null
      ex.selectTrack(idx); val fmt=ex.getTrackFormat(idx); val rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
      if(rate !in 32000..48000 || fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)!=2) return null
      ex.seekTo(start*1000,MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
      val dec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME) ?: return null); codec=dec
      dec.configure(fmt,null,null,0); dec.start()
      val info=MediaCodec.BufferInfo(); val data=ShortArray((rate*length/1000).toInt()*2); var count=0; var eos=false
      while(count<data.size && SystemClock.elapsedRealtime()<deadline) {
        currentCoroutineContext().ensureActive()
        if(!eos) { val i=dec.dequeueInputBuffer(2500); if(i>=0) {
          val buf=dec.getInputBuffer(i) ?: return null; val n=ex.readSampleData(buf,0); eos=n<0
          dec.queueInputBuffer(i,0,max(0,n),if(eos) 0 else ex.sampleTime,if(eos) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
          if(!eos) ex.advance()
        } }
        val i=dec.dequeueOutputBuffer(info,2500)
        if(i==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          val out=dec.outputFormat
          if(out.getInteger(MediaFormat.KEY_SAMPLE_RATE)!=rate || out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)!=2 ||
            (out.containsKey(MediaFormat.KEY_PCM_ENCODING) && out.getInteger(MediaFormat.KEY_PCM_ENCODING)!=AudioFormat.ENCODING_PCM_16BIT)) return null
        } else if(i>=0) {
          val skip=((start*1000-info.presentationTimeUs).coerceAtLeast(0)*rate/1_000_000).coerceAtMost((info.size/4).toLong()).toInt()*4
          val buf=dec.getOutputBuffer(i)
          if(buf!=null && info.size>skip) { buf.limit(info.offset+info.size); buf.position(info.offset+skip)
            val shorts=buf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); val n=min(data.size-count,shorts.remaining()); shorts.get(data,count,n); count+=n }
          dec.releaseOutputBuffer(i,false); if(info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM !=0) break
        }
      }
      return if(count==data.size) Pcm(rate,data) else null
    } finally { runCatching { codec?.stop() }; runCatching { codec?.release() }; ex.release() }
  }

  suspend fun render(ctx:Context,a:PlayableTrack,b:PlayableTrack,plan:AutoMixPlan):Clip? {
    val duration=plan.durationMs; if(duration !in 3000..12000L) return null
    val start=(a.durationMs-duration).coerceAtLeast(0L); val end=SystemClock.elapsedRealtime()+8000
    val out=decode(ctx,Uri.parse(a.uriString),start,duration,end) ?: return null
    val ratio=plan.tempoRatio.coerceIn(.96f,1.04f)
    val incoming=decode(ctx,Uri.parse(b.uriString),plan.incomingCueMs,ceil(duration*ratio.toDouble()).toLong()+128,end) ?: return null
    if(out.rate!=incoming.rate) return null
    val size=out.data.size; val stretched=ShortArray(size)
    if(abs(ratio-1f)<.002f) incoming.data.copyInto(stretched,endIndex=size) else {
      val dsp=AutoMixAudioProcessor(); var consumed=0; var written=0
      try { dsp.configure(AudioProcessor.AudioFormat(out.rate,2,C.ENCODING_PCM_16BIT)); dsp.flush(); dsp.tempoRatio=ratio
        val block=ByteBuffer.allocateDirect(8192).order(ByteOrder.nativeOrder())
        while(consumed<incoming.data.size && written<size) {
          currentCoroutineContext().ensureActive(); if(SystemClock.elapsedRealtime()>end) return null
          val n=min(4096,incoming.data.size-consumed); block.clear(); block.asShortBuffer().put(incoming.data,consumed,n); block.limit(n*2)
          dsp.queueInput(block); consumed+=n; val result=dsp.output.order(ByteOrder.nativeOrder()).asShortBuffer()
          val copied=min(result.remaining(),size-written); result.get(stretched,written,copied); written+=copied
        }
        if(written<size) return null
      } finally { dsp.reset() }
    }
    val rgA=10.0.pow((a.replayGainDb?.takeIf { it.isFinite() } ?: 0.0).coerceIn(-18.0,9.0)/20)
    val rgB=10.0.pow((b.replayGainDb?.takeIf { it.isFinite() } ?: 0.0).coerceIn(-18.0,9.0)/20)
    val file=File.createTempFile("overlap-",".wav",File(ctx.cacheDir,"automix").apply { mkdirs() }); var complete=false
    try { file.outputStream().buffered().use { stream ->
      val h=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
      fun tag(s:String) { h.put(s.toByteArray(Charsets.US_ASCII)) }
      tag("RIFF"); h.putInt(36+size*2); tag("WAVE"); tag("fmt "); h.putInt(16); h.putShort(1); h.putShort(2); h.putInt(out.rate); h.putInt(out.rate*4); h.putShort(4); h.putShort(16); tag("data"); h.putInt(size*2); stream.write(h.array())
      val hpA=StereoBiquadFilter(2); val hpB=StereoBiquadFilter(2); val block=ByteBuffer.allocate(8192).order(ByteOrder.LITTLE_ENDIAN)
      val sweep=if(plan.keyCompatible) 200 else 300
      val shaped=plan.strategy!=AutoMixTransitionStrategy.SHORT_CROSSFADE
      // Run each filter continuously and blend its output. Switching filter state
      // abruptly at the midpoint previously caused a low-frequency discontinuity.
      hpA.configure(BiquadMode.HIGH_PASS,out.rate,sweep.toDouble())
      hpB.configure(BiquadMode.HIGH_PASS,out.rate,sweep.toDouble())
      val limiter=StereoPeakGuard(out.rate)
      val pair=DoubleArray(2)
      for(i in 0 until size step 2) {
        if(i%4096==0) { currentCoroutineContext().ensureActive(); if(SystemClock.elapsedRealtime()>end) return null }
        val t=i.toDouble()/(size-2).coerceAtLeast(1)
        val bassSwap=t*t*(3-2*t)
        val ga=rgA*cos(t*PI/2); val gb=rgB*sin(t*PI/2)
        for(c in 0..1) {
          val x=out.data[i+c]/32768f; val y=stretched[i+c]/32768f
          val aMix=if(shaped) x+(hpA.processSample(c,x)-x)*bassSwap else x.toDouble()
          val bMix=if(shaped) y+(hpB.processSample(c,y)-y)*(1-bassSwap) else y.toDouble()
          pair[c]=aMix*ga+bMix*gb
        }
        val g=limiter.gain(pair[0],pair[1])
        for(c in 0..1) block.putShort((pair[c]*g*32767).roundToInt().coerceIn(-32768,32767).toShort())
        if(!block.hasRemaining()) { stream.write(block.array()); block.clear() }
      }; stream.write(block.array(),0,block.position())
    }; complete=true; return Clip(file,start,plan,a.id,b.id)
    } finally { if(!complete) file.delete() }
  }
}
