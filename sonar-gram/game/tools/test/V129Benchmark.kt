package com.sabbir.sonargram

import kotlin.system.measureNanoTime

/** Keep this fixture source-compatible with 1.2.8 for same-host comparisons. */
object V129Benchmark {
    @JvmStatic fun main(args: Array<String>) { run() }
    fun run(extra:((GameState)->Unit)?=null) {
        val raw128=java.util.zip.GZIPInputStream(java.io.File("tools/test/fixtures/v128-village.json.gz").inputStream()).bufferedReader().use { it.readText() }
        val g=requireNotNull(SaveManager.parseForTest(raw128))
        g.waterLevel=1.2f; g.weather.rainIntensity=.95f; g.weather.changeTimer=150f
        repeat(300) { Simulation.tick(g,.05f) }
        val times=LongArray(1200) { measureNanoTime { Simulation.tick(g,.05f) } }
        val mean=times.average()/1e6; val peak=times.max()/1e6
        val saves=DoubleArray(3); val loads=DoubleArray(3); var bytes=0
        repeat(4) { n ->
            val raw:String
            val save=measureNanoTime { raw=SaveManager.serialize(g) }
            bytes=raw.toByteArray().size
            val load=measureNanoTime { require(SaveManager.parseForTest(raw)?.otherVillages?.size==8) }
            if(n>0) { saves[n-1]=save/1e6; loads[n-1]=load/1e6 }
        }
        println("BENCH ticks=1200 workers=${g.workers.size} population=${g.population} buildings=${g.buildings.size} flooded=${Nature.floodedCount(g)} meanMs=$mean peakMs=$peak bytes=$bytes saveMedianMs=${saves.sorted()[1]} loadMedianMs=${loads.sorted()[1]}")
        require(g.workers.size==50 && Nature.floodedCount(g)>0 && mean<6 && peak<250 && g.buildings.size>=60 && g.population==80 && bytes<5000000 && saves.sorted()[1]<2500 && loads.sorted()[1]<2500)
        extra?.invoke(g)
    }
}
