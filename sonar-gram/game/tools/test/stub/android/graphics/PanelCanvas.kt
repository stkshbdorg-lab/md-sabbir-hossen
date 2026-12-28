@file:Suppress("UNUSED_PARAMETER")
package android.graphics

// Minimal Canvas for exercising VillagePanels layout and input at real pixel sizes.
object Typeface { val DEFAULT_BOLD = Typeface; val DEFAULT = Typeface }
class Paint(flags:Int) {
    companion object { const val ANTI_ALIAS_FLAG=1 }
    enum class Cap { ROUND }
    enum class Join { ROUND }
    var strokeCap=Cap.ROUND; var strokeJoin=Join.ROUND
    var shader:Shader?=null; var colorFilter:LightingColorFilter?=null
    var isFilterBitmap=false; var alpha=255
    enum class Align { CENTER }
    enum class Style { FILL, STROKE }
    var typeface=Typeface.DEFAULT; var textAlign=Align.CENTER; var style=Style.FILL
    var textSize=0f; var strokeWidth=0f; var color=0
    fun measureText(s:String)=s.length*textSize*.5f
}
class Canvas(val width:Int,val height:Int) {
    constructor(b:Bitmap):this(b.width,b.height)
    var depth=0
    var lastFill=0
    fun drawBitmap(b:Bitmap,src:Any?,box:RectF,p:Paint) {}
    var opaqueColors: MutableList<Int>? = null
    fun drawPath(path:Path,p:Paint) { if (p.alpha==255) opaqueColors?.add(p.color) }
    fun drawLine(x:Float,y:Float,u:Float,v:Float,p:Paint) { if (p.alpha==255) opaqueColors?.add(p.color) }
    fun drawOval(box:RectF,p:Paint) {}
    fun rotate(a:Float) {}
    fun scale(x:Float,y:Float) {}
    fun clipRect(x:Float,y:Float,u:Float,v:Float) {}
    val labels=mutableMapOf<String,Pair<Float,Float>>()
    fun save()=depth++
    fun translate(x:Float,y:Float) {}
    fun restore() { depth-- }
    fun restoreToCount(count:Int) { depth=count }
    fun drawText(s:String,x:Float,y:Float,p:Paint) { labels[s]=x to y }
    val roundColors=mutableListOf<Int>()
    fun drawRoundRect(l:Float,t:Float,r:Float,b:Float,x:Float,y:Float,p:Paint) { roundColors.add(p.color) }
    fun drawRect(l:Float,t:Float,r:Float,b:Float,p:Paint) { lastFill=p.color }
}
class LightingColorFilter(mul:Int,add:Int)
open class Shader { enum class TileMode { CLAMP } }
class LinearGradient(x:Float,y:Float,u:Float,v:Float,a:Int,b:Int,mode:Shader.TileMode):Shader()
class RadialGradient(x:Float,y:Float,r:Float,a:Int,b:Int,mode:Shader.TileMode):Shader()
class Bitmap(val width:Int,val height:Int) {
    enum class Config { ARGB_8888 }
    companion object { fun createBitmap(w:Int,h:Int,config:Config)=Bitmap(w,h) }
    fun eraseColor(c:Int) {}
}
class RectF { fun set(l:Float,t:Float,r:Float,b:Float) {} }
class Path {
    fun close() {}
    fun rewind() {}
    fun moveTo(x:Float,y:Float) {}
    fun lineTo(x:Float,y:Float) {}
    fun quadTo(x:Float,y:Float,u:Float,v:Float) {}
    fun cubicTo(x:Float,y:Float,u:Float,v:Float,a:Float,b:Float) {}
}
class Rect { fun set(l:Int,t:Int,r:Int,b:Int) {} }
