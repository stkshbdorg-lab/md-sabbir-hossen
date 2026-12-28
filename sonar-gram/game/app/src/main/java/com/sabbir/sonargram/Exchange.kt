package com.sabbir.sonargram

import org.json.*
import java.io.*
import java.util.zip.*

internal object Scores {
    const val DEFAULT="https://raw.githubusercontent.com/stkshbdorg-lab/md-sabbir-hossen/main/sonar-gram/leaderboard.json"
    data class Entry(val name:String,val village:String,val score:Long,val date:String)
    fun points(g:GameState)=g.population*100L+g.economy.reputation*10L+g.taka/100+g.achievements.count { it.unlocked }*250L
    fun code(g:GameState):String {
        val raw="SG9."+g.mapId+"."+g.population+"."+g.economy.reputation+"."+g.taka+"."+g.achievements.count { it.unlocked }+"."+points(g)
        return raw+"."+Wire.crc(raw.toByteArray())
    }
    fun verify(raw:String):Boolean=runCatching {
        val a=raw.split('.')
        a.size==8 && a[0]=="SG9" && Maps.CATALOG.any { it.id==a[1] } && a.last()==Wire.crc(raw.substringBeforeLast('.').toByteArray()) &&
            a[6].toLong()==100L*a[2].toInt()+10L*a[3].toInt()+a[4].toInt()/100+250L*a[5].toInt()
    }.getOrDefault(false)
    fun parse(raw:String):List<Entry>?=runCatching {
        require(raw.length<=16384)
        val reader=JSONTokener(raw); val root=reader.nextValue(); require(reader.nextClean().code==0)
        val a=if(root is JSONArray) root else (root as JSONObject).getJSONArray("entries")
        require(a.length()<=200)
        List(a.length()) { i ->
            val o=a.getJSONObject(i)
            fun field(key:String)=(o.get(key) as String).trim().also { require(it.length in 1..48 && it.none(Char::isISOControl)) }
            val score=o.get("score") as Number; require(score.toLong()>=0 && score.toDouble()==score.toLong().toDouble())
            Entry(field("name"),field("village"),score.toLong(),field("date"))
        }.sortedByDescending { it.score }
    }.getOrNull()
    fun refresh(dir:File,url:String,fetch:(String)->String?={ RemoteConfig.download(it) }):List<Entry> {
        val file=File(dir,"village-board.json")
        val raw=runCatching { fetch(url) }.getOrNull()
        val rows=raw?.let(::parse) ?: return runCatching { parse(file.readText()) }.getOrNull().orEmpty()
        runCatching { dir.mkdirs(); val tmp=File.createTempFile("board",".tmp",dir)
            try { tmp.writeText(raw); tmp.renameTo(file) } finally { tmp.delete() } }
        return rows
    }
}

/** Export a public view only. No profile, custom names, wallet, promo history,
 * story, settings, other villages, diagnostic files or free-form text. */
internal object Visits {
    const val LIMIT=1500000
    fun code(g:GameState):String {
        val src=JSONObject(SaveManager.snapshot(g)); val dst=JSONObject()
        for(k in listOf("version","mapW","mapH","fineTiles","day","month","year","dayFraction","mapId","buildings","boatX","boatY","boatAngle","animals","floaters","weather","pondLevel","canalBoat","workers","nextWorkerSerial")) if(src.has(k)) dst.put(k,src.get(k))
        val villagers=src.getJSONArray("villagers")
        for(i in 0 until villagers.length()) villagers.getJSONObject(i).apply { remove("name"); remove("job") }
        dst.put("villagers",villagers)
        val guests=src.getJSONArray("guests"); for(i in 0 until guests.length()) guests.getJSONObject(i).remove("name")
        dst.put("guests",guests)
        val works=src.getString("worksV11").split('|').toMutableList(); works[2]="0,0"; dst.put("worksV11",works.joinToString("|"))
        val detail=JSONObject(); for(key in listOf("canals","canalSilt","tileCrop","tileTree")) detail.put(key,src.getJSONObject("v12").opt(key))
        dst.put("v12",detail); dst.put("levelWater",g.waterLevel.toDouble())
        val out=ByteArrayOutputStream(); GZIPOutputStream(out).use { it.write(dst.toString().toByteArray()) }
        val data=out.toByteArray(); return "VIS9."+Wire.encode(data)+"."+Wire.crc(data)
    }
    fun open(raw:String):GameState?=runCatching {
        require(raw.length<=LIMIT); val parts=raw.trim().split('.',limit=3)
        require(parts.size==3 && parts[0]=="VIS9")
        val data=Wire.decode(parts[1]); require(Wire.crc(data)==parts[2])
        val out=ByteArrayOutputStream(); val buf=ByteArray(8192)
        GZIPInputStream(data.inputStream()).use { input -> while(true) {
            val n=input.read(buf); if(n<0) break; require(out.size()+n<=3000000); out.write(buf,0,n)
        } }
        val view=JSONObject(out.toString("UTF-8")); require(view.has("fineTiles") && !view.has("maps") && !view.has("brokenMaps"))
        require(!view.has("tiles") && view.getJSONArray("buildings").length()<=GameState.W*GameState.H)
        require(view.getJSONArray("villagers").length()<=2048 && view.getJSONArray("animals").length()<=8192)
        requireNotNull(SaveManager.parseForTest(view.toString())).apply {
            speed=0; waterLevel=view.optDouble("levelWater",0.0).coerceIn(0.0,2.0).toFloat()
            Nature.updateFlood(this); villageDay.update(this); Haat.arrivals(this)
        }
    }.getOrNull()
}
