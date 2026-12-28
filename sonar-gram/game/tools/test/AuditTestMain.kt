package com.sabbir.sonargram

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.nio.file.Files

private class TouchProbe : GameTouch.Output {
    val marks = BuildMarks()
    val finger = GameTouch(this)
    var taps = 0
    var scrollY = 0f
    var pixels = 60f
    var cam = 4f
    var camY = 0f
    override fun tap(x: Float,y: Float) { taps++; marks.toggle(x.toInt() to y.toInt()) }
    override fun stroke(x: Float,y: Float) { marks.line(x.toInt() to y.toInt(),true) }
    override fun finishStroke(cancel: Boolean) = marks.finish(cancel)
    override fun scroll(dy: Float) { scrollY = (scrollY-dy).coerceIn(0f,150f) }
    override fun camera(x: Float,y: Float,dx: Float,dy: Float,scale: Float) {
        val cm = Official.CameraMath
        val next = cm.zoomedTilePx(pixels,scale)
        cam = cm.anchoredCam(cam,x,pixels,next)-dx/next
        camY = cm.anchoredCam(camY,y,pixels,next)-dy/next
        pixels = next
    }
}
private fun field(): GameState = GameState().apply {
    for (row in tiles) for (t in row) t.type = TileType.GRASS
    taka = 2000; wood = 200
}
private fun BuildMarks.commit(g: GameState,k: Kit): BuildMarks.Result {
    val catalog = ToolCatalog(g.works)
    return build(k) { x,y -> val result = catalog.confirm(catalog.preview(k,x,y)); result.success to result.message }
}
fun auditTests() {
    val p = TouchProbe(); val m = p.marks
    with(p.finger) {
        down(4f,4f,GameTouch.Mode.PAINT,1f,true); move(4.3f,4.1f); up(4.2f,4f,120,true)
        check("tap creates one ghost",m.tiles.single()==4 to 4)
        down(4f,4f,GameTouch.Mode.PAINT,1f,true); move(8f,8f)
        check("orthogonal diagonal paint",m.tiles.size==9)
        pointers(0f,0f,120f,0f)
        check("adding second finger only drops provisional ghosts",m.tiles.single()==4 to 4)
        pointers(-30f,0f,210f,0f,false)
        check("pinch in with simultaneous pan anchors focus",p.pixels==120f && p.cam+90f/p.pixels==5f)
        pointers(-30f,0f,90f,0f); pointers(0f,0f,60f,0f,false)
        check("third finger re-anchor and zoom out",p.pixels==60f && p.cam==4f)
        pointers(0f,0f); move(60f,60f); up(60f,60f,400,true)
        check("remaining pointer pans without tap",p.cam==3f && p.camY == -1f && p.taps==1)
        down(4f,4f,GameTouch.Mode.PAINT,1f,true); move(10f,4f); cancel(); up(10f,4f,10,true)
        check("cancel restores prior marks",m.tiles.single()==4 to 4)
        down(6f,4f,GameTouch.Mode.BUTTON,1f,true); up(9f,4f,80,true)
        down(6f,4f,GameTouch.Mode.BUTTON,1f,true); up(6f,4f,80,false)
        down(6f,4f,GameTouch.Mode.BUTTON,1f,true); up(6f,4f,800,true)
        check("button drag, changed target and long press do nothing",p.taps==1)
        down(0f,200f,GameTouch.Mode.SCROLL,1f,false); move(0f,0f); up(0f,30f,150,true)
        check("scroll clamps and consumes final displacement",p.scrollY==120f && p.taps==1)
        down(2f,2f,GameTouch.Mode.PAN,1f,true); up(62f,2f,100,true)
        check("no MOVE event still pans",p.cam==2f && p.taps==1)
        down(4f,4f,GameTouch.Mode.PAINT,1f,true); up(4f,4f,100,true)
        check("retapping a mark removes it",m.tiles.isEmpty())
        val g = field()
        down(3f,3f,GameTouch.Mode.PAINT,1f,true); move(5f,3f); up(7f,3f,120,true)
        check("road gesture spends nothing until hammer",g.taka==2000 && g.tile(3,3)!!.type==TileType.GRASS && m.tiles.size==5)
        check("hammer charges each road once",m.commit(g,Kit.ROAD).done==5 && g.taka==1950 && m.tiles.isEmpty())
        m.toggle(7 to 3); m.toggle(8 to 3)
        val partial = m.commit(g,Kit.ROAD)
        check("partial hammer keeps failed mark with reason",partial.done==1 && partial.failure.isNotBlank() && m.tiles.single()==7 to 3 && g.taka==1940)
    }
    val g = field(); val cat = ToolCatalog(g.works)
    val bengali = Regex("[অ-হ]")
    check("every tool rejects outside map with Bengali reason", Kit.values().all {
        val r = cat.confirm(cat.preview(it,-1,1)); !r.success && bengali.containsMatchIn(r.message)
    } && g.taka==2000)
    g.tile(1,8)!!.type = TileType.WATER
    m.clear(); m.line(6 to 8,true); m.line(2 to 8,true); m.finish(false)
    check("reverse canal stroke connects from source",m.commit(g,Kit.CANAL).done==5 && g.taka==1500)
    val crop = g.tile(6,9)!!; crop.type = TileType.FARM
    check("fed canal irrigates downstream field",V12.canalIrrigated(g,crop))
    check("canal excludes fixtures and buildings",listOf(Kit.HOUSE,Kit.FARM,Kit.SOLAR).all { cat.preview(it,3,8).error!=null })
    g.v12.canalSilt[V12.idx(3,8)] = 80; g.v12.flowDirty = true
    check("blocked upstream stops irrigation",!V12.canalIrrigated(g,crop) && !V12.canalSource(g,7,8))
    V12.removeCanal(g,3,8); V12.digCanal(g,3,8)
    check("dredging restores flow",V12.canalIrrigated(g,crop))
    V12.removeCanal(g,2,8)
    check("disconnected canal no longer feeds crops",!V12.canalIrrigated(g,crop))
    g.tile(62,4)!!.type = TileType.WATER; V12.digCanal(g,63,4)
    check("flow never wraps to opposite map edge",!V12.canalIrrigated(g,g.tile(0,5)!!))
    check("bridge across opposite banks",cat.confirm(cat.preview(Kit.BRIDGE,62,4)).success && V12.pathHome(g,61,4,63,4).size<=2)
    val farm = g.tile(1,10)!!; farm.type = TileType.FARM
    check("fixture provides irrigation",cat.confirm(cat.preview(Kit.IRRIGATE,1,10)).success && V12.canalIrrigated(g,farm))
    g.floaters.add(Floater(FloaterKind.LOG,1.5f,8.5f,1))
    val oldWood = g.wood; val log = cat.preview(Kit.COLLECT,1,8)
    check("flotsam collection requires hammer",g.wood==oldWood && cat.confirm(log).success && g.wood==oldWood+6 && !cat.confirm(log).success)
    val v = Villager(5.5f,4.5f,"রবি",1); g.villagers.add(v); v.mood = 60
    g.buildings.add(Building(BuildingType.HOUSE,2,2).apply { progress=1f })
    val wallet = g.works.wallet; wallet.redeem("SABBIR")
    check("default hammer spends tokens for festival",cat.confirm(cat.preview(Kit.LANTERN,2,2)).success && wallet.tokens.toInt()==2172)
    g.buildings.add(Building(BuildingType.BARN,6,4).apply { progress=1f })
    val cow = Animal(AnimalKind.COW,5.5f,4.5f,6,4); g.animals.add(cow)
    g.tile(5,4)!!.type = TileType.ROAD; g.dayFraction=.01f; v.activity=Activity.REST; v.sickDays=2
    repeat(2) { EntitySystem.updateKinematics(g,.1f) }
    check("no sleeping on road next to barn",cow.anim!=AnimState.SLEEP && v.anim!=AnimState.SLEEP)
    repeat(100) { Simulation.tick(g,.1f) }
    check("night return reaches barn and shelter",cow.anim==AnimState.SLEEP && V12.insideHome(g,v))
    g.dayFraction=.5f; g.weather.kind=WeatherKind.RAIN; g.weather.changeTimer=90f
    cow.x=4.5f; cow.wait=0f; cow.path.clear()
    repeat(80) { Simulation.tick(g,.1f) }
    check("animals return in daytime rain",cow.x.toInt()==6 && cow.y.toInt()==4)
    val island=GameState()
for(x in 0..1) for(y in 2..3) island.tile(x,y)!!.type=TileType.GRASS
    for (y in 2..5) island.tile(3,y)!!.type=TileType.ROAD
for(x in 3..4) for(y in 6..7) island.tile(x,y)!!.type=TileType.GRASS
    check("nearest reachable relief tent",V12.ensureEmergencyTent(island,Villager(3.5f,2.5f,"রবি",2))==3 to 6)
    val edge=field(); edge.month=2; edge.waterLevel=1f
    val bank=edge.tile(2,2)!!; bank.erosion=1f; edge.tile(1,2)!!.type=TileType.WATER
    Nature.erosionDaily(edge,kotlin.random.Random(1))
    check("erosion converts grass to sand before water",bank.type==TileType.SAND && bank.erosion<1f)
    val a = GameState().apply { generate(); dayFraction=.999f; speed=1 }
    val day = a.day; repeat(90) { Simulation.tick(a,1f/60) }
    check("60 Hz clock crosses midnight",a.day!=day && a.dayFraction<.01f)
    val year = a.year
    repeat(360) { a.dayFraction=.99999f; Simulation.tick(a,.016f) }
    check("360 daily transitions complete a year",a.year==year+1)
    val b = GameState().apply { generate(); taka=9_999_999; level=10 }
    val w = b.works.wallet
    repeat(5) { w.redeem("SABBIR74"); w.redeem("SABBIR") }
    check("both unlimited codes exceed normal balance",w.balance().toInt()==9_999_999+5*9999 && w.tokens.toInt()==11110)
    check("all eight originals once",PromoCodes.CATALOG.size==8 && PromoCodes.CATALOG.all { w.redeem(it.code).success && !w.redeem(it.code).success })
    b.settings.dailyTotalClaims=7
    check("purchase keeps active map",Simulation.buyMap(b,"nodi_par").success && b.mapId=="sonar_char")
    val balance = w.balance(); val other = Simulation.switchMap(b,"nodi_par")!!
    check("cash reserve local, tokens and daily claims global",other.works.wallet.balance().toInt()==other.taka && other.works.wallet.tokens==w.tokens && other.settings.dailyTotalClaims==7)
    other.taka=777; val restored=SaveManager.parseForTest(SaveManager.serialize(other))!!
    val back=Simulation.switchMap(restored,"sonar_char")!!
    check("round trip preserves separate economies",back.works.wallet.balance()==balance && back.otherVillages["nodi_par"]!!.taka==777)
    val all = GameState().apply { generate(); taka=900000; level=10 }
    check("all 9 maps purchased",Maps.CATALOG.drop(1).all { Simulation.buyMap(all,it.id).success } && all.otherVillages.size==8)
    val export = SaveManager.exportText(all)
    println("Full nine-map save bytes="+export.toByteArray().size)
    check("all maps fit export and restore",SaveManager.parseForTest(SaveManager.readImport(export.byteInputStream())!!)!!.otherVillages.keys==all.otherVillages.keys)
    val json = JSONObject(SaveManager.serialize(back)); json.getJSONObject("maps").put("nodi_par","damaged")
    val broken = SaveManager.parseForTest(json.toString())!!
    check("malformed inactive village retained",broken.brokenVillages["nodi_par"]=="damaged" && Simulation.switchMap(broken,"nodi_par")==null)
    json.getJSONArray("tiles").remove(1)
    check("truncated current map rejected",SaveManager.parseForTest(json.toString())==null)
    val shop = GameState().apply { generate(); taka=100000 }
    Economy.buyItem(shop,ShopItem.NET,12)
    check("net charges above 99 survive reload",SaveManager.parseForTest(SaveManager.serialize(shop))!!.economy.netUses==144)
    shop.economy.inventory[ShopItem.CLOTH]=9998
    val cash=shop.taka; Economy.buyItem(shop,ShopItem.CLOTH,2)
    check("bulk purchase refuses full inventory without charge",cash==shop.taka && shop.economy.stock(ShopItem.CLOTH)==9998)
    val live = GameState().apply { generate(); dialogue=null }
    check("present scene for language change",StoryArc.maybePresent(live))
    val speech=live.dialogue; val scene=live.story.presentedScene
    live.works.switchLanguage()
    check("live story language without advancing",live.dialogue!=speech && live.story.presentedScene==scene)
    check("all maps have English descriptions", Maps.CATALOG.all { L10n.mapDesc(live,it)!=it.desc })
    live.works.switchLanguage()
    check("switch back restores dialogue",live.dialogue==speech)
    val first = GameState().apply { generate(); dialogue=Official.welcome(this) }
    first.works.switchLanguage()
    check("welcome follows profile language",first.dialogue!!.startsWith("Welcome,"))
    first.villagers[1].id = first.villagers.first().id
    first.ensureDefaultSystems()
    check("old duplicate villager IDs repaired",first.villagers.map { it.id }.distinct().size==first.villagers.size)
    val ctx = object: Context() { override val filesDir: File = Files.createTempDirectory("sonar-audit").toFile() }
    try {
        val newer = SaveManager.serialize(broken)
        synchronized(a) {
            SaveManager.saveAsync(ctx,a)
            check("import while old game locked",SaveManager.importText(ctx,newer)!=null)
        }
        SaveManager.awaitWriterForTest()
        check("old writer cannot overwrite import",File(ctx.filesDir,"sonargram-save.json").readText()==newer)
        val main = File(ctx.filesDir,"sonargram-save.json")
        val bak = File(ctx.filesDir,"sonargram-save.json.bak")
        bak.writeText(newer); main.delete()
        check("missing main requires recovery",SaveManager.load(ctx)==null && SaveManager.lastLoadRecovered)
        main.writeText("bad")
        check("fresh start preserves good rolling backup",SaveManager.startFresh(ctx,live) && bak.readText()==newer)
        check("UTF-8 stream import",SaveManager.readImport("সোনার গ্রাম".byteInputStream())=="সোনার গ্রাম")
    } finally { ctx.filesDir.deleteRecursively() }
}
