package com.sabbir.sonargram

import android.content.Context
import android.graphics.Canvas
import android.graphics.Bitmap
import org.json.JSONObject
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.CRC32
import kotlin.system.measureNanoTime

private fun verify129(label:String,value:Boolean)=check("v129 "+label,value)
private fun plain129()=GameState().apply {
    for(row in tiles) for(t in row) { t.type=TileType.GRASS; t.height=2f }
    villagers.add(Villager(6.5f,4.5f,"Rupa",1).apply { id=1 }); population=1; nextVillagerId=2
    ensureDefaultSystems(); taka=10000; wood=1000; day=1; month=0; year=1
}
private fun GameState.add129(k:BuildingType,x:Int,y:Int)=Building(k,x,y).apply { progress=1f }.also { buildings.add(it) }
private fun GameState.reload129()=requireNotNull(SaveManager.parseForTest(SaveManager.serialize(this)))

fun v129Tests() {
    val dir=File(Context().filesDir,"v129").also { it.mkdirs() }
    val ctx=object:Context(){ override val filesDir=dir }
    val g=plain129(); g.add129(BuildingType.GROCERY,14,20)
    g.applyConfig(RemoteConfig.parse("""{"wages":{"FIELD":61},"groceryDailyIncome":[32,50,70]}"""))
    require(Workers.hire(g,WorkerRole.FIELD).success); g.taka=200
    val rows=Forecast.week(g)
    verify129("seven daily totals and exact remote wages",rows.size==7 && rows.withIndex().all { (i,d)->
        d.date==i+2 && d.shops==32 && d.expense==61 && d.wages[WorkerRole.FIELD]==61 && d.cash.toInt()==200-(i+1)*29
    } && rows.last().short && rows.last().cash.toInt()==-3 && g.taka==200 && g.day==1)
    val trade=plain129(); trade.day=6; trade.rice=1; trade.veg=70
    trade.add129(BuildingType.MARKET,15,18); trade.add129(BuildingType.WAREHOUSE,30,18)
    trade.v12.apply { bankLoan=700; bankInstalment=100; bankDueDayAbs=8 }
    val sales=Forecast.week(trade); val price=trade.reload129().apply { day=7; Economy.updatePrices(this) }.vegPrice
    verify129("haat warehouse sales, bank due date, no stock loss",sales[0].sales==40*price && sales[1].bank==100 && sales.sumOf { it.bank }==100 && trade.veg==70)
    g.charName="One"; require(SaveManager.save(ctx,g)); g.charName="Two"; g.taka=525; require(SaveManager.save(ctx,g)); require(SaveManager.backupCurrent(ctx))
    val bad=File(dir,"sonargram-save.bak-3-pre-restore.json").apply { writeText("broken") }
    val choices=SaveManager.previews(ctx); val pick=choices.first { it.village=="One" }
    verify129("two dates, rolling and old backups plus damaged entry",pick.valid && pick.date==1 && pick.buildings==1 && pick.money=="200" && pick.people==1 && pick.changed>0 && choices.any { it.village=="Two" && it.money=="525" } && choices.any { it.file==bad && !it.valid })
    verify129("reject damaged",SaveManager.restoreChosen(ctx,choices.first { !it.valid },g)==null && SaveManager.load(ctx)?.charName=="Two")
    g.charName="Current"; g.taka=653
    verify129("selected restore keeps live and damaged backups",SaveManager.restoreChosen(ctx,pick,g)?.taka==200 && SaveManager.load(ctx)?.charName=="One" && SaveManager.previews(ctx).let { list-> list.any { it.village=="Current" && it.money=="653" } && list.any { !it.valid && it.file.readText()=="broken" } })
    dir.listFiles()?.forEach { it.delete() }
    val rice=Seeds.forKit(Kit.RICE)!!; val t=g.tiles[5][7]; t.type=TileType.FARM
    g.month=2; val wet=Simulation.cropYield(g,t); g.month=8; val winter=Simulation.cropYield(g,t)
    verify129("twelve calendars and harvest modifier",Seeds.all.size==12 && Seeds.all.all { s -> (0..11).any { Seeds.grade(s.rate(it))==1 } && s.detail(g).isNotBlank() } && wet>winter && Seeds.multiplier(rice.rate(2))==1.06f && Seeds.multiplier(rice.rate(8))==.89f && Seeds.multiplier(rice.rate(6))==1f)
    val f=Family(22,"Trees"); f.memberIds.addAll(listOf(3,4,2,1)); g.relationships.clear()
    g.relationships.addAll(listOf(Relationship(1,2,RelationKind.PARENT),Relationship(2,3,RelationKind.PARENT),Relationship(2,4,RelationKind.SPOUSE)))
    val branches=FamilyTree.branches(g,f).associateBy { it.id }
    verify129("three generations, spouse and child direction",branches[1]?.generation==0 && branches[4]?.generation==1 && branches[3]?.generation==2 && 4 in branches.getValue(2).spouses && 3 in branches.getValue(2).children)
    val layer=VillageConditions(); val h=plain129(); h.add129(BuildingType.MARKET,10,10); h.day=7
    h.villagers.first().apply { x=9.5f; y=10.5f; activity=Activity.MARKET }
    h.tiles[20][1].type=TileType.WATER
    for(x in 2..6) h.v12.canals.add(V12.idx(x,20))
    h.v12.canalSilt[V12.idx(4,20)]=85; h.add129(BuildingType.EMBANK,6,20)
    layer.scan(h)
    verify129("crowd silt dry dam and no harbour",layer.crowd.sum()==1 && layer.silt[V12.idx(4,20)]==85 && (3..6).map { layer.blocked[V12.idx(it,20)].name }==listOf("NO_PORT","SILT","DRY","DAM"))
    h.add129(BuildingType.GHAT,1,19); h.day=8; layer.scan(h)
    verify129("actual boat planner agrees with overlay",layer.crowd.sum()==0 && layer.blocked[V12.idx(2,20)]==VillageConditions.Block.CLEAR && h.canalBoat.plan(h,V12.idx(2,20))!=null)
    val score=Scores.code(g)
    verify129("score formula and edited checksum",Scores.points(g)==100L+10*g.economy.reputation+6 && Scores.verify(score) && !Scores.verify(score.dropLast(1)+"z"))
    val sample=File("sonar-gram/leaderboard.json").readText()
    val url=RemoteConfig.parse("""{"leaderboardUrl":"https://example.org/ranks.json"}""").leaderboardUrl
    val board=Scores.refresh(dir,url) { if(it==url) sample else null }
    verify129("custom board and offline cache",url.endsWith("ranks.json") && board.single().score==1450L && Scores.refresh(dir,url) { null }==board && Scores.refresh(dir,url) { "bad" }==board)
    g.playerName="PrivateProfile"; g.charName="PrivateVillage"; Simulation.redeemPromo(g,"SABBIR")
    val before=SaveManager.serialize(g); val code=Visits.code(g); val view=requireNotNull(Visits.open(code))
    val decoded=GZIPInputStream(Wire.decode(code.split('.')[1]).inputStream()).bufferedReader().use { it.readText() }
    verify129("public snapshot strips identity and private economy",listOf("PrivateProfile","PrivateVillage","Rupa","usedPromoCodes","playerName","taka").none { it in decoded } && view.works.wallet.tokens.signum()==0)
    view.taka=0; Simulation.tick(view,.05f)
    verify129("isolated paused visit, reject changed code",view.speed==0 && view.buildings.size==g.buildings.size && view.workers.size==1 && Visits.open(code.dropLast(1)+"z")==null && SaveManager.serialize(g)==before)
    val fest=plain129(); fest.fruit=100; fest.mustard=100; fest.fishStock=100; fest.rice=100
    fest.add129(BuildingType.PLAYGROUND,20,24); fest.add129(BuildingType.TEASTALL,27,24)
    verify129("all six seasons",Festivals.all.map { it.month/2 }.toSet()==(0..5).toSet())
    for(event in Festivals.all) {
        fest.month=event.month; fest.day=event.day-1; require(!event.claim(fest)); fest.day++
        val tokens=fest.works.wallet.tokens
        verify129("festival "+event.name.en,Festivals.today(fest)==event && event.claim(fest) && !event.claim(fest) && !event.claim(fest.reload129()) && fest.works.wallet.tokens==tokens+fest.config.festivalTokenReward.toBigInteger())
    }
    plots129(); migrate129(); assets129()
    V129Benchmark.run(::frames129); verify129("benchmark limits",true)
}

private fun plots129() {
    for(k in listOf(Kit.MARKET,Kit.SCHOOL,Kit.CLINIC,Kit.WAREHOUSE)) {
        val g=plain129(); val cat=ToolCatalog(g.works); val f=k.footprint; val v=VillagePanels(g.works)
        val marks=BuildMarks().apply { toggle(10 to 10) }; val canvas=Canvas(1280,720); v.select(k); v.draw(canvas,1f,.1f)
        val last=g.tiles[9+f.h][14]
        fun ghost(type:TileType):Boolean { last.type=type; canvas.roundColors.clear(); v.drawMarks(canvas,marks,0f,0f,38f); return v.ghostProblem==null }
        verify129(k.name+" full red invalid ghost",!ghost(TileType.WATER) && canvas.roundColors.count { it==0x78FF3935 }==f.w*f.h && !ghost(TileType.FARM) && !ghost(TileType.ROAD))
        last.type=TileType.GRASS; last.height=8f
        verify129(k.name+" slope and boundary",cat.preview(k,10,10).error!=null && cat.preview(k,124,10).error!=null)
        last.height=2f
        verify129(k.name+" green ghost and price",ghost(TileType.GRASS) && canvas.roundColors.count { it==0x7835DF80 }==f.w*f.h && cat.preview(k,10,10).cash==k.structureType!!.cost)
        require(cat.confirm(cat.preview(k,10,10)).success)
        val b=g.buildings.single().apply { progress=1f }
        val route=Simulation.findPath(g,8,12,16,12)
        verify129(k.name+" footprint detour, count once, interior collision",f.w==5 && f.h==(if(k==Kit.MARKET) 5 else 4) && route.size>8 && route.all { g.buildingAt(it.first,it.second)==null } && g.countBuilt(b.type)==1 &&
            (10..14).all { x-> (10 until 10+f.h).all { y-> g.buildingAt(x,y)===b && !Simulation.walkable(g,x,y) && cat.preview(Kit.TREE,x,y).error!=null } } && Inspector.describe(g,last.x,last.y)?.title==Inspector.describe(g,10,10)?.title)
        val wood=g.wood
        verify129(k.name+" demolish corner clears whole plot and returns half wood",cat.confirm(cat.preview(Kit.DEMOLISH,last.x,last.y)).success && g.wood==wood+b.type.wood/2 && Kit.MARKET.footprint.problem(g,10,10)==null)
    }
    val g=plain129(); val b=g.add129(BuildingType.HOUSE,10,10)
    for(i in 10..12) { g.tiles[9][i].tree=true; g.tiles[i][9].tree=true }
    val p=V12.pathHome(g,17,11,10,10)
    verify129("side entrance only at end",p.isNotEmpty() && p.dropLast(1).all { g.buildingAt(it.first,it.second)==null } && g.buildingAt(p.last().first,p.last().second)===b)
    for(map in Maps.CATALOG) {
        val fresh=GameState().apply { mapId=map.id; generate() }
        val seen=hashSetOf<Int>(); var valid=true
        for(building in fresh.buildings) building.area.cells(building.x,building.y) { x,y ->
            if(!seen.add(V12.idx(x,y)) || fresh.buildingAt(x,y)!==building || fresh.tile(x,y)?.tree!=false) valid=false
        }
        val loaded=fresh.reload129(); repeat(12){ Simulation.tick(loaded,.05f) }
        verify129(map.id+" non-overlapping generation, load and tick",valid && loaded.mapId==map.id && loaded.elapsed>0 && loaded.tiles.size==96 && loaded.tiles[0].size==128)
    }
}

private fun migrate129() {
    val old=JSONObject(GZIPInputStream(File("tools/test/fixtures/v128-village.json.gz").inputStream()).bufferedReader().use { it.readText() })
    val plots=old.getJSONArray("buildings"); val people=old.getJSONArray("villagers"); val tiles=old.getJSONArray("tiles")
    for(x in 24..28) for(y in 6..9) {
        tiles.getJSONObject(64*y+x).put("t","GRASS").put("tree",false).put("h",2)
        if(y<9) plots.put(JSONObject().put("type",if(x%2==0) "MARKET" else "CLINIC").put("x",x).put("y",y))
    }
    tiles.getJSONObject(64*9+24).put("tree",true).put("tg",.4375)
    tiles.getJSONObject(64*9+25).put("t","FARM").put("c",.625)
    old.getJSONObject("v12").getJSONObject("tileCrop").put((64*9+25).toString(),"JUTE")
    old.getJSONArray("animals").put(JSONObject().put("x",26.5).put("y",9.5).put("hx",26).put("hy",9).put("kind","GOAT"))
    old.put("boatX",1.5).put("boatY",1.5).put("worksV11",old.getString("worksV11").replace("|0,0|","|2222,80000000|"))
    val g=requireNotNull(SaveManager.parseForTest(old.toString()))
    fun kept(game:GameState)=game.otherVillages.size==8 && game.brokenVillages.isEmpty() && game.workers.size==50 && game.villagers.size==people.length() && game.works.wallet.balance().toInt()==80000000+old.getInt("taka") && game.works.wallet.tokens.toInt()==2222 && game.buildings.size==plots.length() && game.animals.single().homeX==52 && game.tiles[18][48].treeGrowth==.4375f && game.tiles[18][48].tree && game.tiles[18][50].crop==.625f && game.v12.tileCrop[V12.idx(50,18)]==V12Crop.JUTE && (0 until plots.length()).all { j ->
        val b=plots.getJSONObject(j); val x=b.getInt("x")*2; val y=b.getInt("y")*2
        game.buildingAt(x+1,y+1)?.let { it.type.name==b.getString("type") && it.x==x && it.y==y && it.legacy }==true
    }
    verify129("dense real 1.2.8 fixture, every site and occupant, wallets, animals, trees, crops, boat",kept(g) && g.riverBoat.x==3f && g.animals.single().x==53f && (0 until people.length()).all { i ->
        val o=people.getJSONObject(i); g.villagerById(o.getInt("id"))?.let { it.name==o.getString("name") && it.x==o.getDouble("x").toFloat()*2 && it.y==o.getDouble("y").toFloat()*2 }==true
    })
    val again=g.reload129(); verify129("dense second load keeps all 9 maps",kept(again)); repeat(40) { Simulation.tick(again,.05f) }
    verify129("legacy remains playable after 40 ticks",again.elapsed>0 && again.villagers.size==80 && again.buildings.size>=plots.length())
}

private fun assets129() {
    val assets=File("app/src/main/assets"); val files=File(assets,"village"); val manifest=JSONObject(File(files,"manifest.json").readText()).getJSONObject("files")
    val opened=mutableListOf<String>()
    fun open(path:String)=File(assets,path).inputStream().also { opened.add(path) }
    val audio=BankStream(::open); val out=ShortArray(1024)
    val texture=Habitat.texture(::open,2)!!
    verify129("one map only, no preloaded audio",opened==listOf("village/manifest.json",Habitat.soil(2)) && texture.size>500000)
    for(i in 0..8) {
        val path=Habitat.soil(i); val data=Habitat.texture(::open,i)!!
        val img=javax.imageio.ImageIO.read(data.inputStream()); verify129(path,img.width==512 && img.height==512 && data.size==manifest.getJSONObject(path.substringAfter('/')).getInt("bytes"))
    }
    for(i in 0..5) {
        val path=Habitat.sound(i); val file=File(assets,path); val entry=manifest.getJSONObject(file.name)
        val crc=CRC32(); file.inputStream().use { input -> val buf=ByteArray(8192); while(true) { val count=input.read(buf); if(count<0) break; crc.update(buf,0,count) } }
        opened.clear(); out.fill(0); repeat(30) { audio.mix(i,1f,out) }
        verify129(path,opened.count { it==path }==1 && opened.none { it.endsWith(".wav") && it!=path } && out.any { it.toInt()!=0 } && file.length()==entry.getLong("bytes") && crc.value==entry.getLong("crc"))
    }
    audio.close(); out.fill(0); BankStream { ByteArray(100).inputStream() }.use { it.mix(0,1f,out) }
    verify129("missing and corrupt asset fallback",out.all { it.toInt()==0 } && Habitat.texture(::open,15)==null && Habitat.texture({ ByteArray(80).inputStream() },2)==null)
    val total=manifest.keys().asSequence().sumOf { manifest.getJSONObject(it).getLong("bytes") }
    verify129("asset size and complete manifest",manifest.length()==15 && total in 42000000..47000000 && files.listFiles()!!.size==16)
    val engine=DepthEngine(); val c=Canvas(1280,720); val g=GameState().apply { generate() }
    engine.ground.texture=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888)
    fun render()=engine.draw(c,g,46f,38f,38f,1280,720,null)
    render(); val builds=engine.ground.builds; repeat(4) { render() }
    verify129("static viewport reuse, no overflow, bounded cache",builds==engine.ground.builds && engine.overflowCount==0 && c.depth==0 && engine.ground.cacheBytes in 1..4000000 && 128*96*Habitat.PX*Habitat.PX*4+Habitat.SOIL_BYTES<=Habitat.CACHE_BYTES)
    engine.ground.release(); verify129("map release",engine.ground.cacheBytes==0 && engine.ground.texture==null)
}


// Canvas commands exercise the real depth queue and asset selection. The JVM
// stub measures traversal, not device rasterization or GPU presentation.
private fun frames129(g:GameState) {
    val engine=DepthEngine(); val c=Canvas(1280,720); val block=ShortArray(1024)
    val dir=File("app/src/main/assets")
    fun open(path:String)=File(dir,path).inputStream()
    val data=requireNotNull(Habitat.texture(::open,Maps.CATALOG.indexOf(g.mapDef())))
    require(javax.imageio.ImageIO.read(data.inputStream()).width==512)
    engine.ground.texture=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888)
    BankStream(::open).use { audio ->
        fun frame(i:Int) {
            Simulation.tick(g,.05f); block.fill(0); audio.mix(g.month/2,.6f,block)
            engine.draw(c,g,38f+i%80*.12f,36f,38f,1280,720,null); c.roundColors.clear()
        }
        repeat(60) { frame(it) }
        val t=LongArray(240) { i -> measureNanoTime { frame(i) } }
        println("FRAME traversal=240 meanMs="+t.average()/1e6+" peakMs="+t.max()/1e6+" cacheBytes="+(engine.ground.cacheBytes+Habitat.SOIL_BYTES))
        require(t.average()<20e6 && t.max()<350e6 && engine.overflowCount==0 && Nature.floodedCount(g)>0 && block.any { it.toInt()!=0 })
    }
}
