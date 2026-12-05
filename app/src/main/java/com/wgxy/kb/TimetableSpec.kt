package com.wgxy.kb

/** 一天的 8 节课（时间来自截图上的节次表） */
data class Period(val index: Int, val start: String, val end: String)

object TimetableSpec {
    val periods = listOf(
        Period(1, "08:30", "09:10"),
        Period(2, "09:20", "10:00"),
        Period(3, "10:20", "11:00"),
        Period(4, "11:10", "11:50"),
        Period(5, "14:00", "14:40"),
        Period(6, "14:50", "15:30"),
        Period(7, "15:40", "16:20"),
        Period(8, "16:30", "17:10")
    )

    private fun minutes(hhmm: String): Int {
        val p = hhmm.split(":")
        if (p.size != 2) return -1
        return (p[0].toIntOrNull() ?: 0) * 60 + (p[1].toIntOrNull() ?: 0)
    }

    /** 用时间把课程映射到第几节到第几节 */
    fun span(start: String, end: String): Pair<Int, Int> {
        val s = minutes(start)
        val e = minutes(end)
        if (s < 0 || e < 0) return 1 to 1
        var startIdx = 1
        for (p in periods) if (minutes(p.start) <= s) startIdx = p.index
        var endIdx = 8
        for (p in periods) {
            if (minutes(p.end) >= e) { endIdx = p.index; break }
        }
        if (endIdx < startIdx) endIdx = startIdx
        return startIdx.coerceIn(1, 8) to endIdx.coerceIn(1, 8)
    }

    fun labelFor(from: Int, to: Int): String =
        if (from == to) "第${from}节" else "第${from}-${to}节"
}
