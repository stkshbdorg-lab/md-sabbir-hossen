package com.sabbir.sonargram

import kotlin.math.*

/** One resident per call, ~100k scalar operations for a full map plus O(V+R+B+F+path).
 * Fixed BFS scratch. Only a changed route allocates path pairs for the existing API.
 * Run 10–20 calls/s, independent of frame count. */
class VillageBrain(private val g: GameState,private val works: VillageWorks? = null) {
    private companion object {
        const val W = GameState.W
        const val N = W*GameState.H
    }
    private val parent = IntArray(N)
    private val distance = IntArray(N)
    private val queue = IntArray(N)
    private val crowd = IntArray(N)
    private val social = FloatArray(N)
    private var cursor = 0
    private var tail = 0
    private var best = 0f
    private var target = 0
    private var action = Activity.HOME
    private var previous = -1
    private fun index(x: Int,y: Int) = if (g.tile(x,y)==null) -1 else y*W+x
    private fun position(v: Villager) = finiteClamp(v.x,32f,0f,127.99f).toInt()+
        W*finiteClamp(v.y,24f,0f,95.99f).toInt()
    private fun visit(i: Int,from: Int) {
        if (parent[i]!=-1) return
        val t = g.tiles[i/W][i%W]
        if (!Land.safe(g,t) || t.tree) return
        parent[i] = from
        distance[i] = distance[from]+1
        queue[tail++] = i
    }
    private fun consider(i: Int,act: Activity,score: Float) {
        if (i<0 || parent[i]<0) return
        val value = score-.64f*distance[i]-crowd[i]*16f+social[i].coerceIn(-15f,9f)+
            (if (previous==i) 4f else 0f)+(if (g.tiles[i/W][i%W].type==TileType.ROAD) 1f else 0f)
        if (value>best) { best = value; target = i; action = act }
    }
    private fun near(x: Int,y: Int,act: Activity,score: Float) {
        val b=g.buildingAt(x,y)
        if(b!=null) { b.area.perimeter(b.x,b.y) { u,v -> consider(index(u,v),act,score) }; return }
        for (a in x-1..x+1) for (row in y-1..y+1) consider(index(a,row),act,score)
    }
    private fun workplace(v: Villager,b: Building): Boolean = when (v.job) {
        "দোকানদার","কামার" -> b.type==BuildingType.MARKET
        "শিক্ষক" -> b.type==BuildingType.SCHOOL
        "ইমাম" -> b.type==BuildingType.MOSQUE
        "মাঝি","জেলে" -> b.type==BuildingType.GHAT
        "চা-ওয়ালা" -> b.type==BuildingType.TEASTALL
        "চিকিৎসক" -> b.type==BuildingType.CLINIC
        "পশুপালক" -> b.type==BuildingType.BARN
        "ব্যাংক কর্মকর্তা" -> b.type==BuildingType.BANK
        "সোলার মিস্ত্রি" -> b.type==BuildingType.SOLARPLANT
        "ছুতার" -> b.progress<1f || b.type==BuildingType.WAREHOUSE
        else -> false
    }
    fun decideNext(): Villager? {
        if (g.villagers.isEmpty()) return null
        cursor %= g.villagers.size
        val v = g.villagers[cursor++]
        if (!Land.rescue(g,v)) return null
        v.x = finiteClamp(v.x,32.5f,.5f,GameState.W-.5f)
        v.y = finiteClamp(v.y,24.5f,.5f,GameState.H-.5f)
        val start = position(v)
        previous = index(v.destX,v.destY)
        parent.fill(-1)
        crowd.fill(0)
        social.fill(0f)
        val shelter = V12.shelterTile(g,v) // v1.2 নিজের ঘর/তাঁবু
        for (k in g.buildings.indices) {
            val b = g.buildings[k]
            if(!Land.canTraverse(b)) b.area.cells(b.x,b.y) { x,y ->
                val i=index(x,y)
                if(i>=0) parent[i]=-2
            }
        }
        // Reachability first. Never send someone through a pond to reach a clinic.
        parent[start] = start
        distance[start] = 0
        queue[0] = start
        tail = 1
        var head = 0
        while (head<tail) {
            val i = queue[head++]
            if (i%W>0) visit(i-1,i)
            if (i%W<W-1) visit(i+1,i)
            if (i>=W) visit(i-W,i)
            if (i<N-W) visit(i+W,i)
        }
        if(shelter!=null) {
            val door=index(shelter.first,shelter.second)
            val home=g.buildingAt(shelter.first,shelter.second)
            if(door>=0 && door!=start && home!=null && Land.safe(g,g.tile(home.x,home.y))) {
                distance[door]=Int.MAX_VALUE
                home.area.perimeter(home.x,home.y) { x,y ->
                    val i=index(x,y)
                    if(i>=0 && parent[i]>=0 && distance[i]+1<distance[door]) { parent[door]=i; distance[door]=distance[i]+1 }
                }
            }
        }
        var friend = -1
        var rival = -1
        for (k in g.relationships.indices) {
            val r = g.relationships[k]
            val other = when (v.id) { r.aId -> r.bId; r.bId -> r.aId; else -> continue }
            if (r.kind==RelationKind.RIVAL || r.affinity<0) rival = other
            else if (r.kind==RelationKind.FRIEND || r.affinity>=75) friend = other
        }
        for (k in g.villagers.indices) {
            val o = g.villagers[k]
            if (o===v) continue
            val dest = index(o.destX,o.destY)
            val i = if (dest<0) position(o) else dest
            crowd[i]++
            val pull = when {
                o.id==rival -> -13f
                o.id==friend -> 8f
                v.familyId>=0 && v.familyId==o.familyId -> 5f
                else -> 0f
            }
            if (pull!=0f) for (x in i%W-1..i%W+1) for (y in i/W-1..i/W+1) {
                val j = index(x,y)
                if (j>=0) social[j] += pull
            }
        }
        val h = Living.routineHour(g)
        val night = h<5f || h>=22f
        val meal = h in 6f..7f || h in 12f..13f || h in 19f..20f
        val rain = finiteClamp(g.weather.rainIntensity,0f,0f,1f)
        val storm = g.weather.kind==WeatherKind.STORM || rain>.7f
        val work = h in 7f..17f && v.age>=15 && !storm
        val thirsty = h in 10f..16f && ((g.dayAbs()+v.id) and 3)==h.toInt()%4
        val poorFood = g.rice<g.population
        val home = g.familyOf(v)
        val sick = v.sickDays>0 || v.health<50
        best = -1000f
        action = Activity.HOME
        target = start
        // রাস্তায় ঘুম নয়: রাতে/ঝড়ে লক্ষ্য নিজের ঘর-তাঁবুর টাইলই
        if ((night || storm) && shelter!=null) {
            val si = index(shelter.first,shelter.second)
            if (si>=0 && parent[si]>=0) {
                target = si
                action = if (start==si) {
                    if (storm && !night) Activity.SHELTER else Activity.SLEEP
                } else Activity.RETURN_HOME
                best = 10000f
            }
        }
        if (best<10000f) consider(start,Activity.REST,10f)
        for (k in g.buildings.indices) {
            val b = g.buildings[k]
            if (index(b.x,b.y)<0 || !b.progress.isFinite()) continue
            if (work && workplace(v,b)) near(b.x,b.y,Activity.WORK,80f)
            if (b.progress<1f) continue
            when (b.type) {
                BuildingType.HOUSE,BuildingType.TENT -> {
                    val own = home?.homeX==b.x && home.homeY==b.y
                    if (own) {
                        val a = when { storm -> Activity.SHELTER; night -> Activity.SLEEP
                            meal -> Activity.EAT; sick -> Activity.REST; else -> Activity.HOME }
                        consider(index(b.x,b.y),a,12f+when {
                            storm || night -> 116f; meal -> 98f; sick -> 85f; else -> 30f })
                    }
                }
                BuildingType.CLINIC -> if (sick) near(b.x,b.y,Activity.CLINIC,185f-v.health.coerceIn(0,100)*.4f)
                BuildingType.SCHOOL -> if (v.age in 5..17 && h in 8f..14f) near(b.x,b.y,Activity.SCHOOL,93f)
                BuildingType.TUBEWELL -> if (thirsty) near(b.x,b.y,Activity.REST,
                    68f+max(0f,finiteClamp(g.weather.temperatureC,28f,5f,48f)-26f)*2f)
                BuildingType.MOSQUE -> if (h in 5f..5.6f || h in 13f..13.6f || h in 18f..19f)
                    near(b.x,b.y,Activity.PRAY,95f)
                BuildingType.MARKET -> if (h in 7f..19f) near(b.x,b.y,Activity.MARKET,
                    if (poorFood && meal) 120f else if (h>=17f) 63f else 36f)
                BuildingType.TEASTALL -> if (!night) near(b.x,b.y,Activity.SOCIAL,65f-v.mood.coerceIn(0,100)*.25f)
                else -> Unit
            }
        }
        if (work && (v.job=="কৃষক" || v.job=="জেলে")) for (row in g.tiles) for (t in row) {
            if (v.job=="কৃষক" && t.type==TileType.FARM) consider(t.y*W+t.x,Activity.WORK,
                75f-rain*25f+(if (t.crop>=1f) 13f else 0f))
            if (v.job=="জেলে" && t.type==TileType.POND) near(t.x,t.y,Activity.WORK,if (g.month in 2..3) 91f else 78f)
        }
        v.activity = action
        v.activityKey = action.name+"@"+(target%W)+","+(target/W)
        v.umbrella = rain>.25f && v.age>=6 && action!=Activity.SLEEP &&
            action!=Activity.SHELTER && action!=Activity.RETURN_HOME
        var stale = previous!=target || v.path.isEmpty() && start!=target
        for (k in v.path.indices) {
            val node = v.path[k]
            val id = index(node.first,node.second)
            if (id<0 || parent[id]<0) { stale = true; break }
        }
        if (stale) {
            v.destX = target%W
            v.destY = target/W
            v.path.clear()
            var i = target
            while (i!=start) { v.path.add(i%W to i/W); i = parent[i] }
            v.path.reverse()
            v.wait = min(.4f,finiteClamp(v.wait,0f,0f,10f))
        }
        return v
    }
}
