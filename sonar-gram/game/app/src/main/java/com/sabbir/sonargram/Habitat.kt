package com.sabbir.sonargram

import java.io.InputStream
import java.io.DataInputStream
import java.util.zip.CRC32
import org.json.JSONObject

/** Single active habitat. Index order matches Maps.CATALOG and Story.seasons. */
internal object Habitat {
    const val CACHE_BYTES=13*1024*1024
    const val PX=16
    const val SAMPLE=2
    const val SOIL_BYTES=512/SAMPLE*(512/SAMPLE)*4
    const val AUDIO_BYTES=75*22050*4
    fun soil(index:Int)="village/meadow$index.png"
    fun sound(season:Int)="village/bank$season.wav"
    fun texture(open:(String)->InputStream,index:Int):ByteArray? = try {
        val path=soil(index)
        val entry=open("village/manifest.json").bufferedReader().use { JSONObject(it.readText()) }.getJSONObject("files").getJSONObject(path.substringAfter('/'))
        val size=entry.getInt("bytes"); require(size in 1..800000)
        val data=ByteArray(size)
        DataInputStream(open(path)).use { it.readFully(data); require(it.read()==-1) }
        require(CRC32().apply { update(data) }.value==entry.getLong("crc"))
        data
    } catch(_:Exception) { null }
}

/** Runs exclusively on the audio thread with one stereo PCM block. */
internal class BankStream(private val open:(String)->InputStream) : AutoCloseable {
    private var source:DataInputStream?=null
    private var current=-1
    private var left=0
    private val buffer=ByteArray(16384)
    private var pos=0; private var end=0
    private var checks:IntArray?=null
    private val crc=CRC32()
    private val header=ByteArray(44)
    override fun close() { runCatching { source?.close() }; source=null; left=0; current=-1; pos=0; end=0; checks=null }
    fun mix(season:Int,level:Float,out:ShortArray) {
        if(level<=0f) { if(source!=null) close(); return }
        if(current==season && source==null) return
        try {
            if(current!=season) close()
            var offset=0
            while(offset<out.size) {
                if(left==0) {
                    close(); current=season
                    val path=Habitat.sound(season)
                    val meta=open("village/manifest.json").bufferedReader().use { JSONObject(it.readText()) }.getJSONObject("files").getJSONObject(path.substringAfter('/'))
                    require(meta.getInt("bytes")==Habitat.AUDIO_BYTES+44)
                    val blocks=meta.getJSONArray("blocks")
                    checks=IntArray((Habitat.AUDIO_BYTES+buffer.size-1)/buffer.size) { blocks.getLong(it).toInt() }
                    val input=DataInputStream(open(path)); source=input
                    input.readFully(header)
                    val h=java.nio.ByteBuffer.wrap(header).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                    require(h.getInt(0)==0x46464952 && h.getInt(8)==0x45564157 && h.getInt(20)==0x20001 &&
                        h.getInt(24)==22050 && h.getShort(34).toInt()==16 && h.getInt(40)==Habitat.AUDIO_BYTES)
                    left=Habitat.AUDIO_BYTES
                }
                if(pos==end) {
                    end=minOf(buffer.size,left); pos=0; source!!.readFully(buffer,0,end)
                    crc.reset(); crc.update(buffer,0,end)
                    require(crc.value.toInt()==checks!![(Habitat.AUDIO_BYTES-left)/buffer.size])
                }
                val n=minOf(end-pos,2*(out.size-offset))
                val start=pos; pos+=n; left-=n
                for(i in start until pos step 2) {
                    val sample=(buffer[i].toInt() and 255) or (buffer[i+1].toInt() shl 8)
                    out[offset]=(out[offset]+sample*level*.56f).toInt().coerceIn(-32768,32767).toShort(); offset++
                }
            }
        } catch(_:Exception) { close(); current=season }
    }
}
