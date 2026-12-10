package com.wgxy.kb

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/** 左侧固定列：节次 1-8 + 时间 + 午休分隔 */
class PeriodColumnView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    val leftW = dp(44f)
    private var rowH = dp(84f)
    private val headerH = dp(52f)
    private val breakH = dp(24f)

    private val paintNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8EAF0"); textSize = dp(14f); textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val paintTime = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6E7483"); textSize = dp(8.5f); textAlign = Paint.Align.CENTER
    }
    private val paintBreak = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2C2C2E") }

    fun setRowHeight(h: Float) {
        if (Math.abs(h - rowH) < 0.5f) return
        rowH = h
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = headerH + rowH * 8 + breakH
        setMeasuredDimension(leftW.toInt(), h.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        var y = headerH
        for (p in TimetableSpec.periods) {
            if (p.index == 5) {
                canvas.drawRect(0f, y, w, y + breakH, paintBreak)
                y += breakH
            }
            val cy = y + rowH / 2
            canvas.drawText(p.index.toString(), w / 2, cy - dp(4f), paintNum)
            canvas.drawText(p.start, w / 2, cy + dp(11f), paintTime)
            canvas.drawText(p.end, w / 2, cy + dp(21f), paintTime)
            y += rowH
        }
    }

    companion object {
        fun headerHDp() = 52f
        fun breakHDp() = 24f
    }
}
