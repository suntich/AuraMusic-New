package com.aura.automix

import android.content.Context
import android.net.Uri
import ai.onnxruntime.*
import java.io.*
import java.nio.*
import kotlinx.coroutines.*
import kotlin.math.*
import org.jtransforms.fft.FloatFFT_1D

/** Offline stereo PCM16 WAV -> instrumental WAV; one spectral window at a time. */
object AccompanimentExporter {
  const val MODEL="mdx_voc_ft"
  suspend fun export(ctx:Context, input:Uri, output:Uri, model:String)=withContext(Dispatchers.IO) {
    require(input!=output)
    val src=File.createTempFile("separate-",".wav",ctx.cacheDir)
    try {
      ctx.contentResolver.openInputStream(input)!!.use { stream -> src.outputStream().use { dest ->
        val buf=ByteArray(65536); var total=0L
        while(true){ensureActive();val n=stream.read(buf);if(n<0)break;total+=n;require(total<=256L*1024*1024){"WAV exceeds 256 MiB"};dest.write(buf,0,n)}
      } }
      RandomAccessFile(src,"r").use { wav ->
        fun tag()=String(ByteArray(4).also(wav::readFully),Charsets.US_ASCII)
        fun u32()=Integer.reverseBytes(wav.readInt()).toLong() and 0xffffffffL
        fun u16()=java.lang.Short.reverseBytes(wav.readShort()).toInt() and 65535
        require(tag()=="RIFF");u32();require(tag()=="WAVE");var fmt=false;var bytes=0L
        while(wav.filePointer+8<=wav.length()) { val id=tag();val n=u32();val start=wav.filePointer;require(start+n<=wav.length());if(id=="fmt "){require(n>=16 && u16()==1 && u16()==2 && u32()==44100L){"Requires 44.1 kHz stereo PCM WAV"};u32();require(u16()==4 && u16()==16);fmt=true};if(id=="data"){bytes=n;break};wav.seek(start+n+(n and 1)) }
        require(fmt && bytes>0 && bytes%4==0L);val offset=wav.filePointer;val frames=bytes/4
        val env=OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { opts -> opts.setIntraOpNumThreads(2);env.createSession(model,opts).use { session ->
          val meta=session.metadata.customMetadata;val n=meta.getValue("n_fft").toInt();val hop=meta.getValue("hop_length").toInt();val f=meta.getValue("dim_f").toInt();val t=meta.getValue("dim_t").toInt()
          require(n in 1024..16384 && hop in 64..n/2 && f in 1..n/2+1 && t in 8..512 && f*t<=2_100_000)
          val length=hop*(t-1);val stride=length-n;require(stride>0)
          val fft=FloatFFT_1D(n.toLong());val win=FloatArray(n){(.5-.5*cos(2*PI*it/n)).toFloat()};val work=FloatArray(n*2);val spec=FloatArray(4*f*t);val data=ByteArray((length+n)*4)
          ctx.contentResolver.openOutputStream(output,"wt")!!.buffered().use { dest ->
            val header=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);fun tag4(v:String){header.put(v.toByteArray(Charsets.US_ASCII))}
            tag4("RIFF");header.putInt(bytes.toInt()+36);tag4("WAVE");tag4("fmt ");header.putInt(16);header.putShort(1);header.putShort(2);header.putInt(44100);header.putInt(176400);header.putShort(4);header.putShort(16);tag4("data");header.putInt(bytes.toInt());dest.write(header.array())
            var pos=0L
            while(pos<frames){ensureActive();val first=pos-n;val from=max(0L,first);val to=min(frames,first+length+n);data.fill(0);wav.seek(offset+4*from);wav.readFully(data,((from-first)*4).toInt(),((to-from)*4).toInt());val pcm=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
              for(ch in 0..1) for(j in 0 until t){for(k in 0 until n){work[2*k]=pcm[2*(j*hop+k)+ch]/32768f*win[k];work[2*k+1]=0f};fft.complexForward(work);for(k in 0 until f){spec[((ch*2)*f+k)*t+j]=work[2*k];spec[((ch*2+1)*f+k)*t+j]=work[2*k+1]}}
              OnnxTensor.createTensor(env,FloatBuffer.wrap(spec),longArrayOf(1,4,f.toLong(),t.toLong())).use { tensor -> session.run(mapOf(session.inputNames.first() to tensor)).use { result -> (result[0] as OnnxTensor).floatBuffer.get(spec) } }
              val count=min(stride.toLong(),frames-pos).toInt();val mix=FloatArray(2*count);val norm=FloatArray(count)
              for(ch in 0..1) for(j in 0 until t){work.fill(0f);for(k in 0 until f){val re=spec[((ch*2)*f+k)*t+j];val im=spec[((ch*2+1)*f+k)*t+j];work[2*k]=re;work[2*k+1]=im;if(k in 1 until n/2){work[2*(n-k)]=re;work[2*(n-k)+1]=-im}};fft.complexInverse(work,true);for(k in 0 until n){val i=j*hop+k-n;if(i in 0 until count){mix[2*i+ch]+=work[2*k]*win[k];if(ch==0) norm[i]+=win[k]*win[k]}}}
              val block=ByteBuffer.allocate(count*4).order(ByteOrder.LITTLE_ENDIAN);for(i in mix.indices)block.putShort((pcm[2*n+i]-32767*mix[i]/norm[i/2].coerceAtLeast(.00001f)).roundToInt().coerceIn(-32768,32767).toShort());dest.write(block.array());pos+=count
            }
          }
        } }
      }
    } finally { src.delete() }
  }
}
