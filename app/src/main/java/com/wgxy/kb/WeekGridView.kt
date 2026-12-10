package com.wgxy.kb

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import java.util.Calendar

/** 右侧可横向分页的 7 天课表（周末无课时只显示 5 天） */
class WeekGridView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private var colW = dp(62f)
    private var rowH = dp(84f)
    private val headerH = dp(52f)
    private val breakH = dp(24f)
    private val pad = dp(3f)
    private val corner = dp(12f)

    private var data: TimetableData? = null
    private var highlightToday = true
    private var colors: Map<String, Int> = emptyMap()

    /** 本周显示几天：5（无周末课）或 7 */
    private var days = 7

    var onCourseClick: ((CourseItem) -> Unit)? = null

    private val paintLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B1E26"); strokeWidth = dp(1f)
    }
    private val paintHead = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8EAF0"); textSize = dp(12.5f); textAlign = Paint.Align.CENTER
    }
    private val paintHeadToday = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5B8CFF"); textSize = dp(12.5f); textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val paintDate = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6E7483"); textSize = dp(9.5f); textAlign = Paint.Align.CENTER
    }
    private val paintDateToday = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#7FA8FF"); textSize = dp(9.5f); textAlign = Paint.Align.CENTER
    }
    private val paintCard = Paint(Paint.ANTI_ALIAS_FLAG)
    private val paintName = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EDEAF7"); textSize = dp(10.5f); isFakeBoldText = true
    }
    private val paintSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A9A4C4"); textSize = dp(8.5f)
    }
    private val paintBreak = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2C2C2E") }
    private val paintBreakText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5B616E"); textSize = dp(10f); textAlign = Paint.Align.CENTER
    }
    private val paintTri = Paint(Paint.ANTI_ALIAS_FLAG)

    private val hits = ArrayList<Pair<RectF, CourseItem>>()
    private var downX = 0f
    private var downY = 0f

    fun setData(d: TimetableData, isCurrentWeek: Boolean, colorMap: Map<String, Int>) {
        data = d
        highlightToday = isCurrentWeek
        colors = colorMap
        // 周六周日都没课就只显示周一到周五
        days = if (d.items.any { it.day >= 6 }) 7 else 5
        requestLayout()
        invalidate()
    }

    fun clearData() {
        data = null
        days = 7
        requestLayout()
        invalidate()
    }

    fun setRowHeight(h: Float) {
        if (Math.abs(h - rowH) < 0.5f) return
        rowH = h
        requestLayout()
        invalidate()
    }

    private fun rowTop(period: Int): Float {
        var y = headerH
        if (period >= 5) y += breakH
        y += (period - 1) * rowH
        return y
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val contentH = (headerH + rowH * 8 + breakH).toInt()
        // 放在 ViewPager2 里时高度由父容器给定
        val h = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            MeasureSpec.getSize(heightMeasureSpec)
        } else {
            contentH
        }
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        hits.clear()
        val d = data
        // 用实际铺开的宽度算列宽，避免测量宽度与实际显示宽度不一致
        if (width > 0) colW = width.toFloat() / days
        val names = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val today = todayIndex()
        val gridW = colW * days

        for (i in 0 until days) {
            val cx = colW * i + colW / 2
            val isToday = highlightToday && i + 1 == today
            canvas.drawText(names[i], cx, dp(21f), if (isToday) paintHeadToday else paintHead)
            if (d != null && d.dates.size >= days) {
                canvas.drawText(Dates.short(d.dates[i]), cx, dp(38f), if (isToday) paintDateToday else paintDate)
            }
        }

        val bottom = headerH + rowH * 8 + breakH
        for (i in 0..days) {
            val x = colW * i
            canvas.drawLine(x, headerH, x, bottom, paintLine)
        }
        var y = headerH
        for (p in TimetableSpec.periods) {
            if (p.index == 5) {
                canvas.drawRect(0f, y, gridW, y + breakH, paintBreak)
                canvas.drawText("午 休", gridW / 2, y + breakH * 0.7f, paintBreakText)
                y += breakH
            }
            canvas.drawLine(0f, y, gridW, y, paintLine)
            y += rowH
        }
        canvas.drawLine(0f, y, gridW, y, paintLine)

        val items = d?.items ?: return
        for (item in items) {
            if (item.day !in 1..days) continue
            val (from, to) = TimetableSpec.span(item.startTime, item.endTime)
            val l = colW * (item.day - 1) + pad
            val r = colW * item.day - pad
            val t = rowTop(from) + pad
            val b = rowTop(to) + rowH - pad
            if (b - t < dp(28f)) continue

            val c = intArrayOf(
                CourseColors.bgOf(item.name, colors),
                CourseColors.accentOf(item.name, colors)
            )
            paintCard.color = c[0]
            val rect = RectF(l, t, r, b)
            canvas.drawRoundRect(rect, corner, corner, paintCard)

            paintTri.color = c[1]
            val path = Path()
            path.moveTo(r - dp(12f), b)
            path.lineTo(r, b - dp(12f))
            path.lineTo(r, b)
            path.close()
            canvas.save()
            canvas.clipRect(rect)
            canvas.drawPath(path, paintTri)
            canvas.restore()

            val tx = l + dp(4f)
            var ty = t + dp(13f)
            val maxW = r - l - dp(7f)
            val small = colW < dp(54f)
            val nameSize = if (small) dp(9f) else dp(10.5f)
            val subSize = if (small) dp(7.5f) else dp(8.5f)
            val lineH = nameSize * 1.25f
            paintName.textSize = nameSize
            wrap(prettyCourseName(item.name), paintName, maxW, if (small) 4 else 3).forEach { line ->
                canvas.drawText(line, tx, ty, paintName)
                ty += lineH
            }
            paintSub.textSize = subSize
            canvas.drawText(ellipsize("@" + shortLocation(item.location), paintSub, maxW), tx, ty + dp(1f), paintSub)
            canvas.drawText(ellipsize(item.teacher, paintSub, maxW), tx, ty + subSize * 1.5f, paintSub)

            hits.add(rect to item)
        }
    }

    private fun todayIndex(): Int =
        when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4; Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7; else -> 0
        }

    private fun shortLocation(loc: String): String {
        if (loc.isEmpty()) return ""
        val m = Regex("^([\\u4e00-\\u9fa5A-Za-z]*\\d*[-]{1,2}\\d+[A-Za-z]?)").find(loc)
        return m?.groupValues?.get(1)?.replace("--", "-") ?: loc
    }

    private fun wrap(text: String, p: Paint, maxWidth: Float, maxLines: Int): List<String> {
        if (text.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        var rest = text
        while (rest.isNotEmpty() && out.size < maxLines) {
            val n = p.breakText(rest, true, maxWidth, null)
            if (n <= 0) break
            val chunk = rest.substring(0, n)
            if (n < rest.length && out.size == maxLines - 1) {
                out.add(chunk.dropLast(1) + "…")
                return out
            }
            out.add(chunk)
            rest = rest.substring(n)
        }
        return out
    }

    private fun ellipsize(text: String, p: Paint, maxWidth: Float): String {
        if (p.measureText(text) <= maxWidth) return text
        var s = text
        while (s.length > 1 && p.measureText("$s…") > maxWidth) s = s.dropLast(1)
        return "$s…"
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_UP -> {
                val moved = kotlin.math.hypot(event.x - downX, event.y - downY)
                // 拖动了就不算点击，避免滑动时误弹详情
                if (moved < dp(10f)) {
                    hits.forEach { (rect, item) ->
                        if (rect.contains(event.x, event.y)) { onCourseClick?.invoke(item); return true }
                    }
                }
            }
        }
        return true
    }
}
