package com.sabbir.sonargram

import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.util.zip.*

/** Base64url without padding, also on API 24-25. */
internal object Wire {
    private const val chars="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    fun encode(bytes:ByteArray)=buildString((bytes.size*4+2)/3) {
        var bits=0; var n=0
        for (b in bytes) {
            bits=(bits shl 8) or (b.toInt() and 255); n+=8
            while(n>=6) { n-=6; append(chars[(bits ushr n) and 63]) }
        }
        if(n>0) append(chars[(bits shl (6-n)) and 63])
    }
    fun decode(s:String):ByteArray {
        require(s.length%4!=1)
        val a=ByteArray(s.length*3/4); var pos=0; var bits=0; var n=0
        for(c in s) {
            val i=chars.indexOf(c); require(i>=0)
            bits=(bits shl 6) or i; n+=6
            if(n>=8) { n-=8; a[pos++]=(bits ushr n).toByte() }
        }
        require(bits and ((1 shl n)-1)==0)
        return a
    }
    fun crc(bytes:ByteArray)=CRC32().apply { update(bytes) }.value.toString(16).padStart(8,'0')
}

internal object FineGrid {
    // Inactive maps need no JSON object per cell. Fixed-size, lossless records
    // keep the nine-map export below the document provider limit.
    fun pack(g:GameState):String {
        val bytes=ByteArrayOutputStream()
        DataOutputStream(BufferedOutputStream(GZIPOutputStream(bytes))).use { out ->
            for (row in g.tiles) for (t in row) with(out) {
                writeByte(t.type.ordinal); writeByte(t.cropKind.ordinal); writeBoolean(t.tree); writeInt(t.treeSeed)
                writeFloat(t.height); writeFloat(t.crop); writeFloat(t.fish); writeFloat(t.weeds); writeFloat(t.moisture)
                writeFloat(t.compost); writeFloat(t.mud); writeFloat(t.fertility); writeFloat(t.erosion); writeFloat(t.treeGrowth); writeFloat(t.fruit)
            }
        }
        return Wire.encode(bytes.toByteArray())
    }
    fun unpack(g:GameState,raw:String) {
        require(raw.length<=900000)
        DataInputStream(BufferedInputStream(GZIPInputStream(Wire.decode(raw).inputStream()))).use { src ->
            fun value(lo:Float=0f,hi:Float=1f)=src.readFloat().also { require(it in lo..hi) }
            for(row in g.tiles) for(t in row) {
                t.type=TileType.entries[src.readUnsignedByte()]; t.cropKind=CropKind.entries[src.readUnsignedByte()]
                t.tree=src.readBoolean(); t.treeSeed=src.readInt(); t.height=value(-64f,64f)
                t.crop=value(-1f); t.fish=value(-1f); t.weeds=value(); t.moisture=value(); t.compost=value()
                t.mud=value(); t.fertility=value(); t.erosion=value(0f,1.2f); t.treeGrowth=value(); t.fruit=value()
            }
            require(src.read()==-1)
        }
    }
    fun expand(g:GameState,t:Tile) {
        // Roads, water and soils cover the original area. Fish, trees and
        // crops remain single resources with their original growth and yield.
        Footprint.OLD.cells(t.x,t.y) { x,y ->
            val d=g.tiles[y][x]
            if (d!==t) {
                d.type=if(t.type==TileType.FARM) TileType.FERTILE else t.type
                d.height=t.height; d.mud=t.mud; d.fertility=t.fertility; d.erosion=t.erosion
                d.tree=false; d.crop=-1f; d.fish=-1f
            }
        }
    }
    fun migrate(o:JSONObject,w:Int,h:Int) {
        val dx=(64-w)/2; val dy=(48-h)/2
        fun index(i:Int):Int { require(i in 0 until w*h); return V12.idx(2*(i%w+dx),2*(i/w+dy)) }
        val offsets=intArrayOf(0,1,GameState.W,GameState.W+1)
        fun coords(obj:JSONObject,x:String,y:String,real:Boolean=false) {
            if(!obj.has(x) || !obj.has(y) || obj.optDouble(x)<0 || obj.optDouble(y)<0) return
            if(real) { obj.put(x,(obj.getDouble(x)+dx)*2); obj.put(y,(obj.getDouble(y)+dy)*2) }
            else { obj.put(x,(obj.getInt(x)+dx)*2); obj.put(y,(obj.getInt(y)+dy)*2) }
        }
        coords(o,"boatX","boatY",true)
        for(key in listOf("buildings","families","villagers","animals","floaters","guests","workers")) {
            val items=o.optJSONArray(key) ?: continue
            for(i in 0 until items.length()) {
                val r=items.getJSONObject(i)
                coords(r,"x","y",key!="buildings"); coords(r,"hx","hy"); coords(r,"homeX","homeY")
                if(key=="workers") {
                    // Routes are transient. Replan jobs with the new adjacency.
                    r.put("site",-1).put("destX",-1).put("destY",-1).put("effort",0)
                    r.put("task",if(r.optInt("unpaid")>0) "UNPAID" else "IDLE")
                }
            }
        }
        o.optJSONObject("v12")?.let { v ->
            for(key in listOf("tileTree","tileCrop","canalSilt")) {
                val src=v.optJSONObject(key) ?: continue
                val dst=JSONObject()
                for(k in src.keys()) {
                    val i=k.toIntOrNull()?.takeIf { it in 0 until w*h } ?: continue
                    for(d in offsets) if(d==0 || key=="canalSilt") dst.put((index(i)+d).toString(),src.get(k))
                }
                v.put(key,dst)
            }
            v.optJSONArray("canals")?.let { src ->
                val dst=JSONArray()
                for(i in 0 until src.length()) for(d in offsets) dst.put(index(src.getInt(i))+d)
                v.put("canals",dst)
            }
        }
        if(o.has("worksV11")) {
            val records=o.getString("worksV11").split('|')
            val result=records.take(3).toMutableList()
            for(r in records.drop(3)) {
                val i=index(r.substringBefore(',').toInt()); val rest=r.substringAfter(',')
                for(d in offsets) if(d==0 || rest=="BRIDGE" || rest.startsWith("ROAD,")) result.add((i+d).toString()+","+rest)
            }
            o.put("worksV11",result.joinToString("|"))
        }
        if(o.has("sim1")) {
            val parts=o.getString("sim1").split(';').toMutableList()
            for(k in listOf(2,11)) if(k in parts.indices && parts[k].isNotEmpty()) parts[k]=parts[k].split('|').joinToString("|") {
                index(it.substringBefore(':').toInt()).toString()+":"+it.substringAfter(':')
            }
            o.put("sim1",parts.joinToString(";"))
        }
        o.optJSONObject("canalBoat")?.let { boat ->
            val src=boat.getJSONArray("route"); val dst=JSONArray()
            for(i in 0 until src.length()) {
                val next=index(src.getInt(i)); if(i>0) dst.put((next+index(src.getInt(i-1)))/2)
                dst.put(next)
            }
            val pos=boat.getDouble("progress")*2
            boat.put("leg",boat.getInt("leg")*2+pos.toInt()).put("progress",pos%1).put("route",dst)
        }
    }
}
