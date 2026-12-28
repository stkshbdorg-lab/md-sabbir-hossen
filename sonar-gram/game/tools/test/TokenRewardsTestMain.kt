package com.sabbir.sonargram

import kotlin.random.Random

fun tokenRewardsTests() {
    fun village()=GameState().apply { generate() }
    fun GameState.reload()=checkNotNull(SaveManager.parseForTest(SaveManager.serialize(this)))
    fun GameState.amount()=works.wallet.tokens.toInt()
    val dhaka=java.util.TimeZone.getTimeZone("Asia/Dhaka")
    val midnight=java.time.LocalDate.of(2026,12,27).atStartOfDay(dhaka.toZoneId())
    val ms=midnight.toInstant().toEpochMilli()
    check("daily local midnight boundary",Official.localDay(ms,dhaka)==midnight.toLocalDate().toEpochDay() &&
        Official.localDay(ms-1,dhaka)==Official.localDay(ms,dhaka)-1)
    val ny=java.util.TimeZone.getTimeZone("America/New_York")
    check("daily DST spring and fall match older saves", listOf("2026-03-08T04:59:59Z","2026-03-08T07:00:00Z","2026-11-01T06:00:00Z").all {
        val instant=java.time.Instant.parse(it)
        Official.localDay(instant.toEpochMilli(),ny)==instant.atZone(ny.toZoneId()).toLocalDate().toEpochDay()
    })
    run {
        val play=village()
        play.buildings.clear()
        play.buildings.add(Building(BuildingType.HOUSE,10,10).apply { progress=1f })
        play.villagers.first().mood=60
        val tools=ToolCatalog(play.works)
        fun lamp()=tools.confirm(tools.preview(Kit.LANTERN,10,10))
        for (day in 1L..3L) Official.claimDaily(play,day)
        check("earned tokens insufficient leaves mood and balance",!lamp().success && play.amount()==30 && play.villagers.first().mood==60)
        val day4=Official.claimDaily(play,4)
        check("day four pays real lamp without promo",day4.tokens==20 && lamp().success && play.amount()==0 && play.villagers.first().mood==65)
        check("earned tokens consumed once",!lamp().success && play.reload().amount()==0 && play.villagers.first().mood==65)
    }
    var g=village()
    for ((i,award) in listOf(5,10,15,20,25,30,50,5).withIndex()) {
        val old=g.amount(); val day=20000L+i
        val claimed=Official.claimDaily(g,day)
        g=g.reload()
        check("daily reward day "+(i+1), claimed.claimed && !Official.claimDaily(g,day).claimed &&
            !Official.claimDaily(g,day-1).claimed && g.amount()==old+award && g.works.wallet.hudEn=="Tokens "+g.amount())
    }
    val old=g.amount()
    val threads=List(8){Thread { Official.claimDaily(g,20010) }}
    threads.forEach{it.start()}; threads.forEach{it.join()}
    check("daily gap resets and simultaneous claims pay once",g.amount()==old+5 && g.settings.dailyStreak==1 && g.settings.dailyTotalClaims==9)
    val money=g.taka; val tokens=g.amount()
    repeat(2) { Simulation.redeemPromo(g,"SABBIR"); Simulation.redeemPromo(g,"SABBIR74") }
    check("promos stack exactly with rewards",g.taka==money+19998 && g.amount()==tokens+4444)
    g=village()
    check("first badge grants ten",g.unlockAchievement("plant_tree") && g.amount()==10)
    g=g.reload()
    check("saved badge has no duplicate award",!g.unlockAchievement("plant_tree") && !g.unlockAchievement("missing") && g.amount()==10)
    g=village(); g.month=0; g.day=5; g.year=1
    val page=checkNotNull(VillageCalendar.next(g)); page.read(g); page.read(g); g=g.reload()
    check("festival once through reload",g.amount()==15 && VillageCalendar.next(g)==null)
    g.year=2; checkNotNull(VillageCalendar.next(g)).read(g)
    check("next year's festival",g.amount()==30)
    g=village(); g.speed=1
    repeat(3) { g.buildings.add(Building(BuildingType.HOUSE,10+it,10).apply{progress=1f}) }
    Achievements.CATALOG.forEach { g.unlockAchievement(it.first) }
    val bank=g.amount(); repeat(3) { Simulation.tick(g,.01f) }
    check("one main quest pays once",g.questIndex==1 && g.amount()==bank+25)
    g=village(); g.v12.hasBoat=true; g.v12.boatDaysLeft=1; g.v12.boatPendingIncome=200
    g=g.reload(); repeat(2){ V12.daily(g) }
    check("own trade pays on return once",g.amount()==5 && g.v12.boatDaysLeft==0)
    g=village(); g.v12.hasBoat=true; g.v12.boatDaysLeft=1; g.v12.boatPendingIncome=0; V12.daily(g)
    check("no boat income no award",g.amount()==0)
    val trade=g.life.trade
    fun trip(export:Boolean, risk:Int, n:Int) {
        trade.trip=NeighborTrade.Trip(0,export,n,80,risk,1)
        repeat(2){trade.daily(Random(1))}
    }
    trip(false,0,2); trip(true,100,1)
    check("imports and completely lost cargo earn nothing",g.amount()==0)
    trip(true,0,3)
    check("neighbour export awards on return once",g.reload().amount()==5)
}
