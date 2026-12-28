package com.sabbir.sonargram

import java.io.File
import kotlin.math.abs
import kotlin.random.Random

private fun v127World(): GameState = GameState().apply {
    for (row in tiles) for (t in row) { t.type=TileType.GRASS; t.height=3f; t.tree=false }
    day=1; month=0; year=1; dayFraction=0f
    weather.kind=WeatherKind.CLEAR; weather.rainIntensity=0f; weather.changeTimer=500f
    taka=10000; wood=10000; rice=30
    ensureDefaultSystems()
}

fun v127Tests() {
    val json="""{"configVersion":9,"gameVersion":"1.2.7","messageBn":"খবর","messageEn":"Notice","wages":{"FIELD":99,"FARM":8,"MARKET":35,"FISH":30,"WOOD":25},"cropGrowMultiplier":2,"cropPriceMultiplier":1.5,"seedCostMultiplier":1.5,"dailyRewardTokens":[9,8,7,6,5,4,3],"questTokenReward":31,"achievementTokenReward":12,"festivalTokenReward":17,"canalCostPerTile":77,"bridgeCostTaka":250,"bridgeCostWood":33,"groceryDailyIncome":[30,50,70],"unknownFutureField":{"ignored":true}}"""
    val cfg=RemoteConfig.parse(json)
    check("v127 future config keeps known fields",cfg.configVersion==9 && cfg.wage(WorkerRole.FIELD)==99 && cfg.wage(WorkerRole.FARM)==8)
    check("v127 bounded multipliers and reward arrays",cfg.cropGrowMultiplier==2f && cfg.cropPrice(40)==60 && cfg.seedCost(10)==15 && cfg.dailyRewardTokens==listOf(9,8,7,6,5,4,3))
    check("v127 all configurable rewards and costs",cfg.questTokenReward==31 && cfg.achievementTokenReward==12 && cfg.festivalTokenReward==17 && cfg.canalCostPerTile==77 && cfg.bridgeCostTaka==250 && cfg.bridgeCostWood==33 && cfg.groceryIncome(2)==50)
    val invalid=RemoteConfig.parse("""{"wages":{"FIELD":99,"FARM":-1,"MARKET":"bad","FISH":999999,"WOOD":0},"cropGrowMultiplier":100,"cropPriceMultiplier":0,"seedCostMultiplier":-2,"dailyRewardTokens":[9,"bad",-1,9999],"questTokenReward":9999,"achievementTokenReward":-1,"festivalTokenReward":"oops","canalCostPerTile":-2,"bridgeCostTaka":999999,"bridgeCostWood":-1,"groceryDailyIncome":[9999,"bad",-1]}""")
    check("v127 invalid fields fall back independently",invalid.wage(WorkerRole.FIELD)==99 && invalid.wage(WorkerRole.FARM)==8 && invalid.wage(WorkerRole.MARKET)==35 && invalid.wage(WorkerRole.FISH)==30 && invalid.wage(WorkerRole.WOOD)==25 && invalid.cropGrowMultiplier==1f && invalid.cropPrice(40)==40 && invalid.seedCost(10)==10)
    check("v127 malformed JSON and types never throw",RemoteConfig.parse("{broken").wage(WorkerRole.FIELD)==45 && RemoteConfig.parse("[]").dailyRewardTokens==RemoteConfig.DEFAULT.dailyRewardTokens && invalid.dailyRewardTokens==listOf(9,10,15,20,25,30,50) && invalid.questTokenReward==25 && invalid.achievementTokenReward==10 && invalid.festivalTokenReward==15 && invalid.canalCostPerTile==100 && invalid.bridgeCostTaka==180 && invalid.bridgeCostWood==24 && invalid.groceryIncome(1)==24)

    val root=File(System.getProperty("sonargram.test.filesDir"),"v127-remote-config")
    root.deleteRecursively()
    val cached=RemoteConfig.refresh(root) { json }
    val cachedFile=File(root,RemoteConfig.CACHE_FILE)
    val rawBefore=cachedFile.readText()
    check("v127 remote config cached separately and round trips",cached.wage(WorkerRole.FIELD)==99 && RemoteConfig.loadCached(root).wage(WorkerRole.FIELD)==99 && cachedFile.isFile)
    check("v127 offline refresh uses last good cache",RemoteConfig.refresh(root) { null }.wage(WorkerRole.FIELD)==99)
    check("v127 malformed refresh preserves cache",RemoteConfig.refresh(root) { "not-json" }.wage(WorkerRole.FIELD)==99 && cachedFile.readText()==rawBefore)
    check("v127 malformed extensions cannot replace cached wages",listOf("{wages:{FIELD:60}}","""{"wages":{"FIELD":65},}""","""{"dailyRewardTokens":[5,,7]}""").all { raw ->
        RemoteConfig.refresh(root) { raw }.wage(WorkerRole.FIELD)==99 && cachedFile.readText()==rawBefore })
    val noCache=File(root.parentFile,"v127-no-cache"); noCache.deleteRecursively()
    check("v127 offline with no cache uses defaults",RemoteConfig.refresh(noCache) { null }.wage(WorkerRole.FIELD)==45 && RemoteConfig.refresh(noCache) { null }.dailyRewardTokens==RemoteConfig.DEFAULT.dailyRewardTokens)

    check("v127 malformed nested and oversized input ignored",RemoteConfig.parse("[".repeat(5000)+"]".repeat(5000))===RemoteConfig.DEFAULT &&
        RemoteConfig.parse(json+" garbage")===RemoteConfig.DEFAULT && RemoteConfig.parse(" ".repeat(17000)+json)===RemoteConfig.DEFAULT)
    check("v127 localized notices and empty defaults",cfg.announcement(true)=="Notice" && cfg.announcement(false)=="খবর" && RemoteConfig.DEFAULT.announcement(false).isEmpty())
    cachedFile.writeText("broken")
    check("v127 failed connection and damaged cache use defaults",RemoteConfig.refresh(root) { throw java.io.IOException() }===RemoteConfig.DEFAULT)
    val pay=v127World(); pay.applyConfig(cfg)
    val hired=Workers.hire(pay,WorkerRole.FIELD).also { check("v127 remote wage charged on hire",it.success && pay.taka==9901 && pay.workers.single().wage==99) }
    val employee=pay.workers.single(); employee.lastPayDay=pay.dayAbs()-1
    Workers.payroll(pay)
    check("v127 remote wage charged by payroll",hired.success && pay.taka==9802)

    fun cropState(config: RemoteConfig): Pair<GameState,Tile> {
        val g=v127World(); g.applyConfig(config)
        val t=g.tile(20,20)!!.apply { type=TileType.FARM; crop=0f; moisture=.86f; weeds=.04f; compost=.85f }
        return g to t
    }
    val (one,tOne)=cropState(RemoteConfig.DEFAULT); val (two,tTwo)=cropState(cfg)
    Simulation.tick(one,1f); Simulation.tick(two,1f)
    check("v127 crop multiplier doubles identical growth",tTwo.crop>tOne.crop && abs(tTwo.crop-2f*tOne.crop)<.00001f)
    check("v127 slow base crop growth remains active",FieldCare.GROWTH_SLOWDOWN>1f && tOne.crop in 0f..0.02f)

    val crops=listOf<Any>()+CropKind.entries+V12Crop.entries
    for ((index,kind) in crops.withIndex()) {
        for (village in listOf(one,two)) {
            val plot=village.tile(5+index,14)!!.apply { type=TileType.FARM; crop=0f }
            if (kind is CropKind) plot.cropKind=kind else village.v12.tileCrop[V12.idx(plot.x,plot.y)]=kind as V12Crop
        }
    }
    Simulation.tick(one,1f); Simulation.tick(two,1f)
    check("v127 all twelve crop kinds respond to double growth",crops.size==12 && crops.indices.all { index ->
        val growth=one.tile(5+index,14)!!.crop
        growth>0f && abs(two.tile(5+index,14)!!.crop-2f*growth)<.00001f })
    val reward=v127World(); reward.applyConfig(cfg)
    val daily=Official.claimDaily(reward,50000)
    check("v127 remote daily token reward applied",daily.claimed && daily.tokens==9 && reward.works.wallet.tokens.toInt()==9)
    reward.unlockAchievement("first_marriage")
    check("v127 remote achievement reward applied",reward.works.wallet.tokens.toInt()==21)
    val zero=RemoteConfig.parse("""{"dailyRewardTokens":[0,10,15,20,25,30,50],"achievementTokenReward":0}""")
    val zeroWorld=v127World(); zeroWorld.applyConfig(zero)
    check("v127 zero token rewards are safe",Official.claimDaily(zeroWorld,50001).tokens==0 && zeroWorld.unlockAchievement("first_marriage") && zeroWorld.works.wallet.tokens.signum()==0)

    val costs=v127World(); costs.applyConfig(cfg)
    costs.tile(19,20)!!.type=TileType.WATER
    costs.tile(30,20)!!.type=TileType.WATER
    val canal=ToolCatalog(costs.works).preview(Kit.CANAL,20,20)
    val bridge=costs.works.preview(VillageWorks.Job.BRIDGE,30,20)
    check("v127 canal quote uses remote per-tile cost",canal.cash==77 && canal.effect.contains(bn(77)))
    check("v127 bridge quote uses both remote costs",bridge.cash==250 && bridge.wood==33)
    check("v127 canal and bridge charge displayed costs",ToolCatalog(costs.works).confirm(canal).success && costs.taka==9923 &&
        costs.works.confirm(bridge).success && costs.taka==9673 && costs.wood==9967)
    val shop=Building(BuildingType.GROCERY,25,20).apply { progress=1f }
    costs.buildings.add(shop)
    check("v127 grocery tiers use remote income",costs.works.groceryIncome(1)==30 && costs.works.groceryIncome(2)==50 && costs.works.groceryIncome(3)==70)

    val price=v127World(); price.buildings.add(Building(BuildingType.MARKET,10,10).apply { progress=1f })
    val base=Economy.currentPrice(price,Good.RICE); price.applyConfig(cfg)
    val soil=price.tile(12,12)!!.apply { type=TileType.FARM }
    Simulation.applyTool(price,Tool.SEED,12,12)
    check("v127 remote seed price debited",soil.crop==0f && price.taka==9977)
    Economy.sellAtMarket(price,Good.RICE,2)
    check("v127 remote crop sale credited",price.taka==9977+2*cfg.cropPrice(base) && price.rice==28)
    val festival=GameState().apply { generate(); applyConfig(cfg); month=0; day=5; year=1 }
    val page=checkNotNull(VillageCalendar.next(festival)); page.read(festival); page.read(festival)
    check("v127 configured festival reward once",festival.works.wallet.tokens.toInt()==17)
    val quest=GameState().apply { generate(); applyConfig(cfg); speed=1 }
    repeat(3) { quest.buildings.add(Building(BuildingType.HOUSE,10+it,10).apply { progress=1f }) }
    Achievements.CATALOG.forEach { quest.unlockAchievement(it.first) }
    val bank=quest.works.wallet.tokens.toInt(); repeat(3) { Simulation.tick(quest,.01f) }
    check("v127 configured quest reward once",quest.questIndex==1 && quest.works.wallet.tokens.toInt()==bank+31)
    check("v127 grocery detail reflects actual upgrade amount",Inspector.describe(costs,25,20)!!.lines.any { ("+"+bn(20)) in it })
    val leveled=v127World(); leveled.tile(31,23)!!.apply { type=TileType.FARM; crop=1f }
    val worker=Workers.hire(leveled,WorkerRole.FIELD).let { check("v127 field worker hired for level test",it.success); leveled.workers.single() }
    worker.xp=Workers.XP_PER_LEVEL-5
    val oldSpeed=worker.workSpeed; val oldWage=worker.wage
    repeat(800) { if (leveled.harvested==0) Workers.tick(leveled,.1f) }
    check("v127 completed field work gains XP and levels",leveled.harvested==1 && worker.xp==Workers.XP_PER_LEVEL && worker.level==2)
    check("v127 level raises worker speed and wage",worker.workSpeed>oldSpeed && worker.wage>oldWage)

    val cared=Tile(TileType.FARM,2,2)
    cared.crop=0f; cared.moisture=.1f; cared.weeds=.8f; cared.compost=.1f
    check("v127 field care prioritizes water and restores moisture",FieldCare.needed(cared)==WorkerTask.WATER && FieldCare.perform(cared,WorkerTask.WATER) && cared.moisture==.86f)
    check("v127 field care removes weeds with a visible tending task",FieldCare.needed(cared)==WorkerTask.WEED && FieldCare.perform(cared,WorkerTask.WEED) && cared.weeds==.04f && Scene.TEND!=Scene.NONE)
    check("v127 field care fertilizes soil with a visible compost scene",FieldCare.needed(cared)==WorkerTask.FERTILIZE && FieldCare.perform(cared,WorkerTask.FERTILIZE) && cared.compost==.85f && Scene.COMPOST!=Scene.NONE)
    val names=mutableSetOf<String>()
    names += StoryArc.CHARACTERS.map { it.villagerName ?: it.name }
    names += StoryCast.visitors.map { it.villagerName ?: it.name }
    names += Names.ADULT; names += Names.BABY; names += Names.GUEST_RELATIVE; names += Names.GUEST_TRADER
    for (i in 0 until 8) names += "হাট:"+Haat.description(v127World(),i).substringBefore(" ·")
    val workerNames=WorkerRole.entries.flatMap { role -> (0 until Workers.MAX_PER_ROLE).map { Workers.name(role,it).first } }
    names += listOf("সজল","মিতা")
    names += workerNames
    val missing=names-LifeStories.registeredNames()
    check("v127 every named villager, guest, cast member and worker has a story",missing.isEmpty() && names==LifeStories.registeredNames() && workerNames.toSet().size==50)
    val storyGame=v127World()
    val all=LifeStories.registeredNames().toList()
    val complete=all.all { key -> LifeStories.chapters(storyGame,key).size==6 && LifeStories.chapters(storyGame,key).all { it.length>40 } }
    storyGame.settings.language=Lang.EN
    val english=all.all { key -> LifeStories.chapters(storyGame,key).size==6 && LifeStories.chapters(storyGame,key).all { it.length>40 } }
    check("v127 every registered biography has six Bengali and English chapters",complete && english)
    check("v127 worker biographies are individually written",workerNames.map { LifeStories.chapters(storyGame,it).joinToString() }.toSet().size==50)

    check("v127 each identity has an independent bilingual narrative",all.size==117 && Lang.entries.all { lang ->
        storyGame.settings.language=lang
        val chapters=all.flatMap { LifeStories.chapters(storyGame,it) }
        chapters.toSet().size==117*6 && chapters.all { text -> text.any { it in 'অ'..'৿' } == (lang==Lang.BN) }
    })
    check("v127 age gates and family events apply across the whole catalogue",all.all { key ->
        val v=Villager(2.5f,2.5f,key,1)
        listOf(0 to 1,12 to 2,18 to 3,60 to 4).all { (age,count) ->
            v.age=age; LifeStories.person(storyGame,v).parts.size==count
        } && LifeStories.memorial(storyGame,LifeStories.Memory(100,key,70,"সজল",listOf("মিতা"))).parts.map { it.stage }==LifeStories.Stage.entries.take(7)
    })
    val lives=v127World()
    val adult=Villager(10.5f,10.5f,"হাসান",1).apply { id=700; age=10 }
    val spouse=Villager(11.5f,10.5f,"শারমিন",2).apply { id=701; age=24 }
    lives.villagers.addAll(listOf(adult,spouse)); lives.population=2; lives.nextVillagerId=702
    val childhood=LifeStories.person(lives,adult)
    check("v127 life story hides later stages from a child",childhood.parts.map { it.stage }==listOf(LifeStories.Stage.CHILDHOOD))
    adult.age=25
    lives.buildings.add(Building(BuildingType.HOUSE,10,11).apply { progress=1f })
    check("v127 marriage changes current life story",Living.marry(lives,adult,spouse) && LifeStories.person(lives,adult).parts.any { it.stage==LifeStories.Stage.MARRIAGE })
    val child=Living.birthChild(lives,adult,Random(2))
    check("v127 birth appears in parent story",child!=null && LifeStories.person(lives,adult).parts.any { it.stage==LifeStories.Stage.CHILDREN })
    adult.age=60
    check("v127 elder story opens with age",LifeStories.person(lives,adult).parts.any { it.stage==LifeStories.Stage.ELDER })
    repeat(2) { lives.villagers.add(Villager(13.5f,14.5f,Names.ADULT[it],it).apply { id=lives.nextVillagerId++ }) }
    lives.population=lives.villagers.size
    check("v127 death moves family into journal",Living.handleDeath(lives,adult) && adult !in lives.villagers && lives.lifeMemories.single().spouse==spouse.name && lives.lifeMemories.single().children==listOf(child!!.name))
    val saved=checkNotNull(SaveManager.parseForTest(SaveManager.serialize(lives)))
    check("v127 memorial reload retains surviving family",saved.lifeMemories==lives.lifeMemories && LifeStories.person(saved,saved.villagerById(701)!!).parts.any { it.stage==LifeStories.Stage.MARRIAGE && adult.name in it.text })
    crewTests(cfg)
    check("v127 memorial preserves life-story family",LifeStories.memorial(lives,lives.lifeMemories.last()).parts.any { it.stage==LifeStories.Stage.MEMORY })
}

private fun crewTests(cfg: RemoteConfig) {
    fun crew() = v127World().apply {
        villagers.add(Villager(21.5f,21.5f,"হাসান",1).apply { id=1 })
        population=1; nextVillagerId=2
        buildings.add(Building(BuildingType.MARKET,32,22).apply { progress=1f })
        ensureDefaultSystems()
    }
    val g=crew()
    check("v127 starting cap is five per job",Workers.capacity(g)==5)
    repeat(6) { g.buildings.add(Building(BuildingType.HOUSE,20+it,24).apply { progress=1f }) }
    check("v127 ten per job and no eleventh",Workers.capacity(g)==10 && WorkerRole.entries.all { role ->
        (1..10).all { Workers.hire(g,role).success } && !Workers.hire(g,role).success
    })
    check("v127 fifty distinct employees and exact first payroll",g.workers.map { it.id }.distinct().size==50 &&
        g.workers.map { it.name }.distinct().size==50 && Workers.dailyWages(g)==1430 && g.taka==8570)
    g.workers[3].apply { skill=4; xp=95 }
    val copy=checkNotNull(SaveManager.parseForTest(SaveManager.serialize(g)))
    check("v127 fifty workers retain XP skill level pay identity",copy.workers.size==50 && copy.workers[3].level==4 &&
        copy.workers.zip(g.workers).all { (a,b) -> a.xp==b.xp && a.skill==b.skill && a.name==b.name && a.id==b.id && a.wage==b.wage })
    copy.applyConfig(cfg)
    check("v127 configuration reprices existing workers by level",copy.workers[3].wage==159 && copy.workers[0].wage==99)
    val target=g.workers[3]; val others=g.workers-target
    check("v127 dismiss just one and reuse free slot with fresh id",Workers.fire(g,target).success && g.workers==others &&
        !Workers.fire(g,target).success && Workers.hire(g,target.role).success && g.workers.last().let { it.id!=target.id && it.name==target.name && it.xp==0 })
    for (mult in listOf(.25,4.0)) {
        val freight=crew(); freight.applyConfig(RemoteConfig.parse("""{"cropPriceMultiplier":$mult}"""))
        val quoted=freight.canalBoat.quote(freight)
        freight.canalBoat.restore(freight,intArrayOf(),0,0f,quoted)
        val restored=checkNotNull(SaveManager.parseForTest(SaveManager.serialize(freight)))
        check("v127 cargo keeps agreed rice price after offline reload at $mult",restored.canalBoat.payout==quoted && restored.canalBoat.cargo==5)
    }
    val old=crew()
    for(role in WorkerRole.entries) { require(Workers.hire(old,role).success); old.workers.last().skill=role.ordinal+2 }
    val doc=org.json.JSONObject(SaveManager.serialize(old)); doc.remove("nextWorkerSerial")
    repeat(5) { val w=doc.getJSONArray("workers").getJSONObject(it); w.remove("serial"); w.remove("nameSlot"); w.remove("xp") }
    val migrated=checkNotNull(SaveManager.parseForTest(doc.toString()))
    check("v127 five legacy roles retain names and convert skill to level",migrated.workers.size==5 && migrated.workers.zip(old.workers).all { (a,b) ->
        a.role==b.role && a.name==b.name && a.skill==b.skill && a.level==b.skill && a.xp==(b.skill-1)*30 })
    val poor=crew(); repeat(4) { require(Workers.hire(poor,WorkerRole.FIELD).success) }
    poor.day++; poor.taka=91
    val hired=poor.workers.toList(); val pause=Workers.payroll(poor).orEmpty()
    check("v127 partial payroll pauses exactly unpaid workers",poor.taka==1 && hired.take(2).all { it.unpaid==0 } &&
        hired.drop(2).all { it.unpaid==1 && it.task==WorkerTask.UNPAID && it.name in pause } && Workers.payroll(poor)==null)
    poor.day++; poor.taka=45
    val quit=Workers.payroll(poor).orEmpty()
    check("v127 two consecutive missed wages only",poor.workers==hired.take(2) && hired[1].unpaid==1 && poor.taka==0 && hired.drop(2).all { it.name in quit })
    val plot=v127World(); repeat(5) { require(Workers.hire(plot,WorkerRole.FIELD).success) }
    val t=plot.tile(32,24)!!.apply { type=TileType.FARM; crop=.2f; moisture=.1f; weeds=.8f; compost=.1f }
    val scenes=linkedSetOf<Scene>()
    repeat(240) {
        Workers.tick(plot,.1f); require(plot.workers.count { it.site>=0 }<=1)
        plot.workers.forEach { w -> if (w.scene!=Scene.NONE) scenes+=w.scene }
    }
    check("v127 exclusive field care performs all three actions in order",scenes.toList()==listOf(Scene.FIELD_WATER,Scene.TEND,Scene.COMPOST) &&
        t.moisture==.86f && t.weeds==.04f && t.compost==.85f && plot.workers.sumOf { it.xp }==15)
    t.crop=1f; repeat(200) { Workers.tick(plot,.1f) }
    check("v127 five workers reap and resow one plot once",plot.harvested==1 && t.crop==0f && plot.workers.sumOf { it.xp }==25)
    val pet=crew(); repeat(5) { require(Workers.hire(pet,WorkerRole.FARM).success) }
    pet.animals.add(Animal(AnimalKind.COW,31.5f,23.5f,31,23))
    repeat(200) { Workers.tick(pet,.1f) }
    check("v127 five handlers collect one cow once",pet.animals.single().collectedDay==pet.dayAbs() && pet.workers.sumOf { it.xp }==5)
    val market=crew(); repeat(5) { require(Workers.hire(market,WorkerRole.MARKET).success) }
    market.rice=41; market.wood=200; market.veg=0; market.mustard=0; market.fishStock=0
market.fruit=0; Economy.updatePrices(market)
    val money=market.taka; val rate=Economy.currentPrice(market,Good.RICE)
    repeat(6) { Workers.tick(market,.1f) }
    check("v127 sellers work concurrently at a single market",market.workers.count { it.task==WorkerTask.SELL }==5)
    repeat(500) { Workers.tick(market,.1f) }
    check("v127 five sellers respect protected rice and exact proceeds",market.rice==30 && market.taka==money+11*rate)
    val xp=crew(); Workers.hire(xp,WorkerRole.FIELD)
    repeat(6) { xp.tile(30+it,20)!!.apply { type=TileType.FARM; crop=1f } }
    repeat(1000) { if (xp.harvested<6) Workers.tick(xp,.1f) }
    val worker=xp.workers.single()
    check("v127 six completed jobs earn first level from zero",xp.harvested==6 && worker.level==2 && worker.xp==30 && worker.nextLevelXp==30 && worker.wage==54 && worker.workSpeed>1f && "লেভেল" in xp.message)
    check("v127 static biographies label future chapters",LifeStories.person(xp,worker).parts.let { it.size==6 && it.takeLast(3).all { p -> "আগামী" in p.text } })
}
