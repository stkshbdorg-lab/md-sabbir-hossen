package com.sabbir.sonargram

import com.sabbir.sonargram.BuildingType.*

/** North-west anchor, dimensions in fine cells. */
data class Footprint(val w:Int, val h:Int) {
    inline fun cells(x:Int,y:Int,visit:(Int,Int)->Unit) {
        for (v in y until y+h) for (u in x until x+w) visit(u,v)
    }
    inline fun perimeter(x:Int,y:Int,visit:(Int,Int)->Unit) {
        for (u in x until x+w) { visit(u,y+h); visit(u,y-1) }
        for (v in y until y+h) { visit(x-1,v); visit(x+w,v) }
    }
    fun problem(g:GameState,x:Int,y:Int):String? {
        fun msg(b:String,e:String)=if(L10n.isEn(g)) e else b
        var low=Float.POSITIVE_INFINITY; var high=Float.NEGATIVE_INFINITY
        cells(x,y) { u,v ->
            val t=g.tile(u,v) ?: return msg("জায়গা মানচিত্রের বাইরে।","Footprint extends beyond the map.")
            if (Land.water(g,t) || t.flooded) return msg("পানি বা খাল আছে। শুকনো ডাঙা চাই।","Water or canal in the way. Choose dry land.")
            if (t.type==TileType.FARM || t.type==TileType.ROAD) return msg("জমি বা রাস্তা আছে।","Farm or road in the way.")
            if (t.tree || t.crop>=0 || t.fish>=0 || g.buildingAt(u,v)!=null || g.works.at(t)!=null)
                return msg("গাছ, ভবন বা সরঞ্জাম আছে। খালি ডাঙা চাই।","Tree, building or fixture in the way.")
            if (g.works.busy(u,v)) return msg("মানুষ বা পশু সরে গেলে চেষ্টা করুন।","Wait for people or animals to move.")
            low=minOf(low,t.height); high=maxOf(high,t.height)
        }
        if (!low.isFinite() || high-low>4f) return msg("ঢাল বেশি। জমি সমান করুন।","Too steep. Grade the land.")
        if (w*h>1) {
            perimeter(x,y) { u,v -> if (Simulation.walkable(g,u,v)) return null }
            return msg("পাশে হাঁটার পথ রাখুন।","Leave a walkable entrance.")
        }
        return null
    }
    companion object {
        val ONE=Footprint(1,1)
        val OLD=Footprint(2,2)
        private val sizes=BuildingType.entries.map { when(it) {
            ROAD,TUBEWELL,EMBANK,GHAT -> ONE
            TENT,TEASTALL -> OLD
            GROCERY,FISH_MARKET,MEAT_SHOP,CLOTH_SHOP -> Footprint(3,2)
            HOUSE,BARN,BANK,SOLARPLANT -> Footprint(3,3)
            WAREHOUSE,SCHOOL,CLINIC -> Footprint(5,4)
            MOSQUE,MARKET,PLAYGROUND -> Footprint(5,5)
        } }
        fun of(t:BuildingType)=sizes[t.ordinal]
    }
}
val Kit.structureType get()=if(rule==Rule.BUILD) BuildingType.valueOf(if(this==Kit.BANKBLDG) "BANK" else name) else null
val Kit.footprint get()=structureType?.let(Footprint::of) ?: Footprint.ONE
fun Building.distance(u:Int,v:Int)=maxOf(x-u,0,u-x-area.w+1)+maxOf(y-v,0,v-y-area.h+1)

/** Keep object iteration and collision lookup consistent even on iterator removal. */
internal class Sites : AbstractMutableList<Building>() {
    private val all=ArrayList<Building>()
    private val grid=arrayOfNulls<Building>(GameState.W*GameState.H)
    override val size get()=all.size
    override fun get(index:Int)=all[index]
    fun at(x:Int,y:Int)=if(x in 0 until GameState.W && y in 0 until GameState.H) grid[V12.idx(x,y)] else null
    private fun cover(b:Building) {
        b.area.cells(b.x,b.y) { x,y ->
            if(x in 0 until GameState.W && y in 0 until GameState.H && (at(x,y)==null || x==b.x && y==b.y)) grid[V12.idx(x,y)]=b
        }
    }
    private fun rebuild() { grid.fill(null); for (b in all) cover(b) }
    override fun add(index:Int,element:Building) { all.add(index,element); cover(element); modCount++ }
    override fun removeAt(index:Int)=all.removeAt(index).also { rebuild(); modCount++ }
    override fun set(index:Int,element:Building)=all.set(index,element).also { rebuild() }
    override fun clear() { all.clear(); grid.fill(null); modCount++ }
}
