package com.aura.music.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.File
import java.io.RandomAccessFile
import java.util.Locale

internal const val DEFAULT_FONT = "system"
internal const val PINGFANG_FONT = "pingfang-bold"
internal data class InstalledFace(val id:String,val label:String,val file:File?=null,val index:Int=0,val weight:Int=400)

/** Public Android fonts only. Do not enumerate other apps' storage or request media permissions. */
internal object AppFonts {
  private val named = listOf("sans-serif", "serif", "monospace", "sans-serif-condensed", "sans-serif-light", "casual", "cursive")
  private val pingNames = listOf("pingfangscbold","pingfangscsemibold","苹方简粗体","苹方简中粗体")
  private fun isPing(name:String)=name.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit).let { key -> pingNames.any { it in key } }
  private val available:List<InstalledFace> by lazy {
    val generic=named.map { InstalledFace("family:$it",it) }
    (generic + if(Build.VERSION.SDK_INT>=29) modernFaces() else emptyList()).distinctBy {it.id}.sortedBy {it.label.lowercase(Locale.ROOT)}
  }
  fun catalog():List<InstalledFace> = available
  @RequiresApi(29) private fun modernFaces()=android.graphics.fonts.SystemFonts.getAvailableFonts().mapNotNull { font ->
    val file=font.file ?: return@mapNotNull null
    val index=font.ttcIndex;val name=runCatching { faceName(file,index) }.getOrNull() ?: "${file.nameWithoutExtension}${if(index>0) " #$index" else ""}"
    InstalledFace("face:${file.absolutePath}:$index:${font.style.weight}",name,file,index,font.style.weight)
  }
  private fun imported(c:Context)=File(c.noBackupFilesDir,"app-pingfang.font")
  private fun pingIndex(file:File):Int? = runCatching {
    RandomAccessFile(file,"r").use { f ->
      val count=if(f.readInt()==0x74746366){f.seek(8);f.readInt().coerceIn(0,128)}else 1
      (0 until count).firstOrNull { isPing(faceName(file,it).orEmpty()) }
    }
  }.getOrNull()
  private fun load(file:File,index:Int):Typeface? = if(Build.VERSION.SDK_INT>=26) Typeface.Builder(file).setTtcIndex(index).build()
    else if(index==0) Typeface.createFromFile(file) else null
  fun resolve(c:Context,id:String):Typeface? = when {
    id==DEFAULT_FONT -> null
    id==PINGFANG_FONT -> {
      val file=imported(c);val index=pingIndex(file)
      if(index!=null) load(file,index) else catalog().firstOrNull {isPing(it.label)}?.let { load(it.file!!,it.index) }
        ?: listOf("PingFangSC-Semibold","PingFangSC-Bold").firstNotNullOfOrNull { name ->
          Typeface.create(name,Typeface.NORMAL).takeUnless { it==Typeface.create("sans-serif",Typeface.NORMAL) || it==Typeface.DEFAULT }
        }
    }
    id.startsWith("family:") -> id.removePrefix("family:").takeIf { it in named }?.let { Typeface.create(it,Typeface.NORMAL) }
    else -> catalog().firstOrNull { it.id==id }?.let { load(it.file!!,it.index) }
  }
  /** Validate before replacing the previously selected font. No persistent grant to external storage. */
  fun importPing(c:Context,uri:Uri):Boolean {
    if(uri.scheme!="content") return false
    val tmp=File.createTempFile("ping-", ".font",c.noBackupFilesDir)
    try {
      c.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { out ->
        val buf=ByteArray(64*1024);var bytes=0L
        while(true){val n=input.read(buf);if(n<0)break;bytes+=n;if(bytes>96L*1024*1024)return false;out.write(buf,0,n)}
      } } ?: return false
      val index=pingIndex(tmp) ?: return false
      if(load(tmp,index)==null)return false
      return tmp.renameTo(imported(c))
    } finally {tmp.delete()}
  }
  /** SFNT full/PostScript name for a particular TTC face; bounded reads for untrusted documents. */
  private fun faceName(file:File,index:Int):String? = RandomAccessFile(file,"r").use { f ->
    val start=if(f.readInt()==0x74746366){f.seek(8);val n=f.readInt();if(index !in 0 until n || index>=128)return null;f.seek(12L+index*4);f.readInt().toLong() and 0xffffffffL}else {if(index!=0)return null;0L}
    f.seek(start+4);val tables=f.readUnsignedShort();if(tables>512)return null
    for(i in 0 until tables){f.seek(start+12+16L*i);if(f.readInt()!=0x6e616d65)continue
      f.skipBytes(4);val off=f.readInt().toLong() and 0xffffffffL;f.seek(off+2);val count=f.readUnsignedShort();val strings=off+f.readUnsignedShort()
      var fallback:String?=null
      for(j in 0 until minOf(count,4096)){f.seek(off+6+12L*j);val platform=f.readUnsignedShort();f.skipBytes(2);val lang=f.readUnsignedShort();val id=f.readUnsignedShort();val len=f.readUnsignedShort();val pos=f.readUnsignedShort()
        if(platform !in listOf(0,3) || id !in listOf(4,6) || len !in 2..512 || strings+pos+len>f.length())continue
        f.seek(strings+pos);val data=ByteArray(len);f.readFully(data);val name=String(data,Charsets.UTF_16BE).trim();if(name.isEmpty())continue
        if(lang==0x409 && id==4)return name
        if(fallback==null || isPing(name))fallback=name
      };return fallback
    };null
  }
}
