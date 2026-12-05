package com.wgxy.kb

import android.content.Context
import org.json.JSONObject

/**
 * 课程配色：
 * - 同一门课在任何周、任何页面都是同一个颜色（按课程名持久化）
 * - 同一周里的不同课程尽量分配不同颜色（16 色，超出才复用）
 */
object CourseColors {

    val bg = intArrayOf(
        0xFF2A2350.toInt(), // 紫
        0xFF13313D.toInt(), // 青
        0xFF3A2420.toInt(), // 橙
        0xFF1D3326.toInt(), // 绿
        0xFF33203A.toInt(), // 品红
        0xFF3A3320.toInt(), // 黄
        0xFF1F2A44.toInt(), // 蓝
        0xFF3A1F2B.toInt(), // 玫红
        0xFF232A33.toInt(), // 钢灰蓝
        0xFF3A1A1E.toInt(), // 正红
        0xFF25203A.toInt(), // 紫罗兰
        0xFF14303A.toInt(), // 天蓝
        0xFF3A2A18.toInt(), // 琥珀
        0xFF1B2A1B.toInt(), // 草绿
        0xFF301F35.toInt(), // 淡紫
        0xFF2A2030.toInt()  // 灰紫
    )

    val accent = intArrayOf(
        0xFF8F7DFF.toInt(),
        0xFF4FC3E8.toInt(),
        0xFFFF9A6B.toInt(),
        0xFF5FD99A.toInt(),
        0xFFD48DFF.toInt(),
        0xFFF2C94C.toInt(),
        0xFF7FB2FF.toInt(),
        0xFFFF7A9C.toInt(),
        0xFF8FA6BF.toInt(),
        0xFFFF5C6C.toInt(),
        0xFFA78BFA.toInt(),
        0xFF58C4DD.toInt(),
        0xFFE8A55C.toInt(),
        0xFF7ED37E.toInt(),
        0xFFC792EA.toInt(),
        0xFFB39DDB.toInt()
    )

    private const val SP = "course_colors"
    private const val KEY = "map"

    fun bgOf(name: String, map: Map<String, Int>): Int = bg[(map[name] ?: 0) % bg.size]
    fun accentOf(name: String, map: Map<String, Int>): Int = accent[(map[name] ?: 0) % accent.size]

    /** 给这一组课程分配颜色索引，返回 课程名 -> 索引 */
    fun assign(ctx: Context, names: Collection<String>): Map<String, Int> {
        val prefs = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE)
        val saved = HashMap<String, Int>()
        runCatching {
            val o = JSONObject(prefs.getString(KEY, "{}") ?: "{}")
            o.keys().forEach { saved[it] = o.optInt(it, 0) }
        }

        val used = saved.values.toHashSet()
        val out = HashMap<String, Int>()
        var changed = false

        for (n in names.distinct()) {
            val existing = saved[n]
            if (existing != null) {
                out[n] = existing
                continue
            }
            // 找一个还没被占用的颜色
            var idx = -1
            for (i in bg.indices) {
                if (i !in used) { idx = i; break }
            }
            if (idx < 0) idx = Math.abs(n.hashCode()) % bg.size
            used.add(idx)
            saved[n] = idx
            out[n] = idx
            changed = true
        }

        if (changed) {
            runCatching {
                val o = JSONObject()
                saved.forEach { (k, v) -> o.put(k, v) }
                prefs.edit().putString(KEY, o.toString()).apply()
            }
        }
        return out
    }
}
