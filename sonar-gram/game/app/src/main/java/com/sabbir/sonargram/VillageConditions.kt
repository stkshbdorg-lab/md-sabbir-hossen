package com.sabbir.sonargram

import android.graphics.Canvas
import android.graphics.Paint

/** One flood fill per wet component, shared by all canal cells in it. */
internal class VillageConditions {
    private companion object { const val W=GameState.W; const val N=W*GameState.H }
    enum class Block(val bn:String,val en:String) { CLEAR("",""), SILT("প","S"), DRY("শু","D"), DAM("বাঁ","B"), NO_PORT("ঘা","P") }
    val crowd=IntArray(N)
    val silt=IntArray(N)
    val blocked=Array(N){Block.CLEAR}
    private val seen=BooleanArray(N)
    private val queue=IntArray(N)
    private var next=0L
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign=Paint.Align.CENTER }
    fun scan(g:GameState) {
        crowd.fill(0); seen.fill(false); silt.fill(-1); blocked.fill(Block.CLEAR)
        val market=Haat.market(g)
        if(market!=null) {
            fun count(v:Villager) {
                val x=v.x.toInt(); val y=v.y.toInt()
                if(market.distance(x,y)<=6 && g.tile(x,y)!=null) crowd[V12.idx(x,y)]++
            }
            for(v in g.guests) if(v.haatSlot>=0 || v.activity==Activity.MARKET) count(v)
            for(v in g.villagers) if(v.activity==Activity.MARKET || v.scene==Scene.BARGAIN) count(v)
        }
        val boat=g.canalBoat
        for(i in g.v12.canals) {
            silt[i]=g.v12.canalSilt[i] ?: 0
            if(g.buildingAt(i%W,i/W)!=null) blocked[i]=Block.DAM
            else if(silt[i]>=80) blocked[i]=Block.SILT
            else if(!boat.wet(g,i)) blocked[i]=Block.DRY
        }
        for(start in g.v12.canals) {
            if(seen[start] || blocked[start]!=Block.CLEAR) continue
            var head=0; var tail=0; var ports=0
            fun add(i:Int) {
                if(!seen[i] && g.buildingAt(i%W,i/W)==null && boat.wet(g,i)) { seen[i]=true; queue[tail++]=i }
            }
            add(start)
            while(head<tail) {
                val i=queue[head++]
                if(boat.landing(g,i)) ports++
                if(i%W>0) add(i-1)
                if(i%W<W-1) add(i+1)
                if(i>=W) add(i-W)
                if(i<N-W) add(i+W)
            }
            for(j in 0 until tail) {
                val i=queue[j]
                if(silt[i]>=0 && ports<=1 && (ports==0 || boat.landing(g,i))) blocked[i]=Block.NO_PORT
            }
        }
    }
    fun draw(c:Canvas,g:GameState,x:Float,y:Float,z:Float,overlay:Boolean) {
        val fair=Festivals.today(g)
        if(fair!=null) for(b in g.buildings) {
            val l=(b.x-x)*z; val top=(b.y-y)*z; val span=b.area.w*z
            if(span<2*z || l+span<0 || top<0 || l>c.width || top>c.height) continue
            p.strokeWidth=2f; p.color=0xffffe682.toInt(); c.drawLine(l,top,l+span,top,p)
            for(n in 0..6) {
                p.color=if(n%2==0) 0xffffb935.toInt() else 0xffed4160.toInt()
                val a=l+span*n/7f; c.drawRoundRect(a,top,a+z*.18f,top+z*.28f,z*.06f,z*.06f,p)
            }
        }
        if(!overlay) return
        val now=System.nanoTime()
        if(now>=next) { scan(g); next=now+400000000L }
        p.textSize=z*.38f
        for(v in maxOf(0,y.toInt())..minOf(GameState.H-1,(y+c.height/z).toInt()))
            for(u in maxOf(0,x.toInt())..minOf(W-1,(x+c.width/z).toInt())) {
                val i=v*W+u; val a=(u-x)*z; val b=(v-y)*z
                if(silt[i]<0 && crowd[i]==0) continue
                val reason=blocked[i]
                p.color=when { crowd[i]>0 -> ((120+crowd[i]*38).coerceAtMost(244) shl 24) or 0x8d24c9
                    reason!=Block.CLEAR -> 0xdaaf1927.toInt(); silt[i]>=40 -> 0xd5915819.toInt(); else -> 0xc300746a.toInt() }
                c.drawRect(a,b,a+z,b+z,p); p.color=-1
                val label=if(crowd[i]>0) g.number(crowd[i]) else g.words(reason.bn,reason.en)+g.number(silt[i])
                c.drawText(label,a+z*.5f,b+z*.65f,p)
            }
    }
}
