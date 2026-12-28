package com.sabbir.sonargram

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

/** The two rows of live resource values. Keep paint local to avoid changing map tint or opacity. */
internal class ResourceHud {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }

    fun draw(c: Canvas, g: GameState, u: Float, left: Float, width: Float) {
        val en = L10n.isEn(g)
        val wallet = g.works.wallet
        val chipW = (width - 16f*u) / 3
        val chipH = 42f*u
        val textW = chipW - 14f*u
        if (textW <= 0f) return
        fun chip(i: Int, label: String) {
            val x = left + (i%3)*(chipW+8f*u)
            val y = (10f + (i/3)*48f)*u
            paint.style = Paint.Style.FILL
            paint.color = 0xC81C4A34.toInt()
            c.drawRoundRect(x,y,x+chipW,y+chipH,12f*u,12f*u,paint)
            paint.style = Paint.Style.STROKE
            paint.color = 0x5AFFD166
            paint.strokeWidth = 1.6f*u
            c.drawRoundRect(x,y,x+chipW,y+chipH,12f*u,12f*u,paint)
            paint.style = Paint.Style.FILL
            paint.color = 0xFFFFE9B8.toInt()
            paint.textSize = finiteClamp(21f*u*g.settings.fontScale,20f,8f,140f)
            val measured = paint.measureText(label)
            if (measured > textW) paint.textSize *= textW / measured
            c.drawText(label,x+chipW/2f,y+chipH*.64f,paint)
        }
        chip(0, (if (en) "💰 Taka " else "💰 টাকা ") + wallet.displayBalance())
        chip(1, (if (en) "🌾 Rice " else "🌾 ধান ") + L10n.num(g,g.rice))
        chip(2, (if (en) "🪵 Wood " else "🪵 কাঠ ") + L10n.num(g,g.wood))
        chip(3, (if (en) "👥 People " else "👥 মানুষ ") + L10n.num(g,g.population))
        chip(4, (if (en) "😊 Happy " else "😊 সুখ ") + L10n.num(g,g.happiness) + "%")
        chip(5, "🪙 " + if (en) wallet.hudEn else wallet.hudBn)
    }
}
