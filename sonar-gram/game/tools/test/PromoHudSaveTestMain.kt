package com.sabbir.sonargram

import android.content.Context
import android.graphics.Canvas
import org.json.JSONObject
import java.io.File

/** Exercise the same redemption, HUD drawing and asynchronous disk writer as GameView. */
fun promoHudSaveTests() {
    val main = File("app/src/main/java/com/sabbir/sonargram/MainActivity.kt").readText()
    val handler = main.substringAfter("fun redeemPromo(raw: String) {").substringBefore("\n    }")
    check("promo form passes input to simulation and requests redraw and save on success",
        "gameView.redeemPromo(promoInput.text.toString())" in main &&
        "Simulation.redeemPromo(g, raw)" in handler && "if (result.success) queueSave()" in handler &&
        "invalidate()" in handler && "SaveManager.saveAsync(context, g)" in main)

    val ctx = object : Context() {
        override val filesDir = File(super.filesDir,"promo-hud")
    }
    val file = File(ctx.filesDir, "sonargram-save.json")
    val hud = ResourceHud()
    var g = GameState().apply { generate(); taka=1500 }
    var expectedTokens = 0L
    var expectedTaka = 1500L
    // Do not derive the expected figures from the wallet's formatter or constants.
    fun digits(n: Long, lang: Lang) = if (lang==Lang.EN) n.toString() else
        n.toString().map { "০১২৩৪৫৬৭৮৯"[it-'0'] }.joinToString("")
    fun verify(phase: String) {
        check("$phase balances tokens=$expectedTokens taka=$expectedTaka",
            g.works.wallet.tokens==expectedTokens.toBigInteger() && g.works.wallet.balance()==expectedTaka.toBigInteger() &&
            g.usedPromoCodes.none { it=="SABBIR" || it=="SABBIR74" })
        val savedLanguage=g.settings.language
        for (lang in Lang.values()) {
            g.settings.language=lang
            val c=Canvas(1280,720)
            hud.draw(c,g,1f,500f,610f)
            val money = (if (lang==Lang.EN) "💰 Taka " else "💰 টাকা ") + digits(expectedTaka,lang)
            val tokens = (if (lang==Lang.EN) "🪙 Tokens " else "🪙 টোকেন ") + digits(expectedTokens,lang)
            val a=c.labels[money]; val b=c.labels[tokens]
            check("$phase HUD $money and $tokens", c.labels.size==6 && a!=null && b!=null &&
                a.first in 500f..700f && a.second in 10f..52f && b.first in 910f..1110f && b.second in 58f..100f)
        }
        g.settings.language=savedLanguage
    }
    fun saveAndReload(phase: String, queued: Boolean=false) {
        if (!queued) SaveManager.saveAsync(ctx,g)
        SaveManager.awaitWriterForTest()
        val json=JSONObject(file.readText())
        val cash=minOf(10_000_000L,expectedTaka)
        val wallet=json.getString("worksV11").split('|')[2]
        check("$phase disk cash=$cash tokens=$expectedTokens reserve="+(expectedTaka-cash),
            !SaveManager.writeFailed && json.getLong("taka")==cash && wallet=="$expectedTokens,"+(expectedTaka-cash))
        val prior=g
        g=checkNotNull(SaveManager.load(ctx))
        check("$phase fresh load from primary",g!==prior && !SaveManager.lastLoadRecovered && g.settings.language==prior.settings.language)
        verify("$phase loaded")
    }
    fun redeem(code: String, n: Int) {
        val tokenCode=code=="SABBIR"
        val result=Simulation.redeemPromo(g,code)
        if (tokenCode) expectedTokens+=2222 else expectedTaka+=9999
        val phase="$code #$n"
        check("$phase accepted with correct amount",result.success && result.taka==(if(tokenCode) 0 else 9999) &&
            digits(if(tokenCode) 2222 else 9999,g.settings.language) in result.message.replace(",",""))
        verify("$phase live")
        saveAndReload(phase)
    }
    verify("promo baseline")
    for (n in 1..3) {
        g.settings.language=if(n==2) Lang.EN else Lang.BN
        redeem("SABBIR",n)
        redeem("SABBIR74",n)
    }
    // Keep the same wallet and cross the cash ceiling twice, including after a load.
    g.taka=10_000_000; expectedTaka=10_000_000
    redeem("SABBIR74",4)
    redeem("SABBIR74",5)
    // Queue a save after every success without waiting between rapid submissions.
    repeat(20) {
        kotlin.check(Simulation.redeemPromo(g,"SABBIR").success)
        SaveManager.saveAsync(ctx,g)
        kotlin.check(Simulation.redeemPromo(g,"SABBIR74").success)
        SaveManager.saveAsync(ctx,g)
    }
    expectedTokens+=20*2222; expectedTaka+=20*9999
    verify("20 rapid pairs live")
    saveAndReload("20 rapid pairs",queued=true)
}
