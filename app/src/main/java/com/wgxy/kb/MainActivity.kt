package com.wgxy.kb

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val api by lazy { WgxyApi(this) }

    private var meta: Meta? = null
    private var week: Int = 1
    private var userPickedWeek = false
    private var lastTodayDate = ""
    private val cache = HashMap<Int, TimetableData>()

    private lateinit var pageWeek: View
    private lateinit var pageToday: View
    private lateinit var pageProfile: View

    private lateinit var weekGrid: WeekGridView
    private lateinit var periodColumn: PeriodColumnView
    private lateinit var weekScroll: ScrollView
    private lateinit var tvWeek: TextView
    private lateinit var progress: ProgressBar
    private lateinit var tvEmpty: TextView

    private lateinit var indicator: View
    private lateinit var tabToday: View
    private lateinit var tabWeek: View
    private lateinit var tabProfile: View
    private var currentTab = 1

    // 底栏手势
    private var downX = 0f
    private var isDragging = false
    private var indicatorW = 0
    private val tabCenters = floatArrayOf(0f, 0f, 0f)

    private val iconIds = intArrayOf(R.id.icToday, R.id.icWeek, R.id.icProfile)
    private val labelIds = intArrayOf(R.id.tvTabToday, R.id.tvTabWeek, R.id.tvTabProfile)

    private val quotes = arrayOf(
        "知识让人头秃",
        "早八人的命也是命",
        "今天也要好好上课",
        "坚持一下，快放假了",
        "课表在手，天下我有",
        "别睡了，起来上课",
        "努力的人运气不会太差"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        pageWeek = findViewById(R.id.pageWeek)
        pageToday = findViewById(R.id.pageToday)
        pageProfile = findViewById(R.id.pageProfile)

        weekGrid = findViewById(R.id.weekGrid)
        periodColumn = findViewById(R.id.periodColumn)
        weekScroll = findViewById(R.id.weekScroll)
        tvWeek = findViewById(R.id.tvWeek)
        progress = findViewById(R.id.progress)
        tvEmpty = findViewById(R.id.tvEmpty)

        indicator = findViewById(R.id.navIndicator)
        tabToday = findViewById(R.id.tabToday)
        tabWeek = findViewById(R.id.tabWeek)
        tabProfile = findViewById(R.id.tabProfile)

        weekGrid.onCourseClick = { item -> showDetail(item) }

        findViewById<ImageView>(R.id.btnPrevWeek).setOnClickListener {
            if (week > 1) { week--; userPickedWeek = true; showWeek() }
        }
        findViewById<ImageView>(R.id.btnNextWeek).setOnClickListener {
            val max = meta?.maxWeek ?: 30
            if (week < max) { week++; userPickedWeek = true; showWeek() }
        }
        findViewById<ImageView>(R.id.btnRefresh).setOnClickListener { sync(true) }

        setupBarTouch()

        pageProfile.findViewById<TextView>(R.id.btnLogout).setOnClickListener { confirmLogout() }

        Reminders.ensureChannel(this)

        // 行高按屏幕自适应：整屏放下 8 节课，不需要上下滑
        weekScroll.doOnLayout { sv ->
            val h = sv.height
            if (h <= 0) return@doOnLayout
            val d = resources.displayMetrics.density
            val reserved = 100f * d        // 给底部悬浮栏留位
            val header = 52f * d
            val brk = 24f * d
            val rowH = ((h - reserved - header - brk) / 8f).coerceIn(54f * d, 110f * d)
            periodColumn.setRowHeight(rowH)
            weekGrid.setRowHeight(rowH)
        }

        val cm = api.cachedMeta()
        if (cm != null) {
            meta = cm
            week = cm.nowWeek
            api.cachedWeek(cm, week)?.let {
                cache[week] = it
                renderWeek(it)
                buildToday(it)
            }
        }

        if (!api.hasSession()) { backToLogin(); return }

        switchTab(1)
        sync(false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) layoutIndicator(false)
    }

    override fun onResume() {
        super.onResume()
        // 跨天（或手动改了系统时间）时，当日页要跟着变
        val d = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())
        if (d != lastTodayDate) {
            lastTodayDate = d
            refreshToday()
        }
    }

    // ---------------- 底栏 ----------------

    private fun switchTab(index: Int) {
        currentTab = index
        pageToday.visibility = if (index == 0) View.VISIBLE else View.GONE
        pageWeek.visibility = if (index == 1) View.VISIBLE else View.GONE
        pageProfile.visibility = if (index == 2) View.VISIBLE else View.GONE
        layoutIndicator(true)
    }

    private fun layoutIndicator(animate: Boolean) {
        val bar = findViewById<View>(R.id.bottomBar)
        bar.post {
            val tabs = arrayOf(tabToday, tabWeek, tabProfile)
            val tab = tabs[currentTab]
            if (tab.width <= 0) return@post
            val iw = (tab.width * 0.8f).toInt()
            indicatorW = iw
            val lp = indicator.layoutParams
            if (lp.width != iw) {
                lp.width = iw
                indicator.layoutParams = lp
                indicator.requestLayout()
            }
            // 记录三个标签的中心（相对底栏），供拖动/点按判定用
            val barLoc = IntArray(2)
            bar.getLocationInWindow(barLoc)
            for (i in tabs.indices) {
                val loc = IntArray(2)
                tabs[i].getLocationInWindow(loc)
                tabCenters[i] = loc[0] - barLoc[0] + tabs[i].width / 2f
            }
            val targetX = tabCenters[currentTab] - iw / 2f
            indicator.post {
                if (animate) {
                    indicator.animate()
                        .x(targetX)
                        .setDuration(320)
                        .setInterpolator(android.view.animation.OvershootInterpolator(1.05f))
                        .start()
                } else {
                    indicator.x = targetX
                }
            }
        }
        paintTabColors(currentTab)
    }

    // ---------------- 底栏手势（点按 + 拖动） ----------------

    private fun setupBarTouch() {
        val bar = findViewById<View>(R.id.bottomBar)
        val slop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        bar.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.x
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!isDragging && Math.abs(e.x - downX) > slop) isDragging = true
                    if (isDragging) {
                        moveIndicatorTo(e.x)
                        paintTabColors(nearestTab(e.x))
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    switchTab(nearestTab(e.x))
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    switchTab(currentTab)
                    isDragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun nearestTab(x: Float): Int {
        var best = 0
        var bestD = Float.MAX_VALUE
        for (i in tabCenters.indices) {
            val d = Math.abs(tabCenters[i] - x)
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        return best
    }

    /** 拖动过程中让高光跟着手指走（限制在最左/最右标签之间） */
    private fun moveIndicatorTo(x: Float) {
        if (indicatorW <= 0 || tabCenters[2] <= 0f) return
        val minX = tabCenters[0] - indicatorW / 2f
        val maxX = tabCenters[2] - indicatorW / 2f
        indicator.animate().cancel()
        indicator.x = (x - indicatorW / 2f).coerceIn(minX, maxX)
    }

    private fun paintTabColors(selected: Int) {
        for (i in 0 until 3) {
            val on = i == selected
            findViewById<ImageView>(iconIds[i]).setColorFilter(
                if (on) Color.parseColor("#E8EAF0") else Color.parseColor("#8A8F9C")
            )
            findViewById<TextView>(labelIds[i]).setTextColor(
                if (on) Color.parseColor("#E8EAF0") else Color.parseColor("#8A8F9C")
            )
        }
    }

    // ---------------- 同步 ----------------

    private fun sync(force: Boolean) {
        progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            var ok = false
            var attempt = 0
            while (attempt < 2 && !ok) {
                try {
                    val m = api.fetchMeta()
                    meta = m
                    // 先保证服务器"当前周"有数据（它同时提供日期锚点）
                    if (cache[m.nowWeek] == null) {
                        cache[m.nowWeek] = api.fetchWeek(m, m.nowWeek)
                    }
                    val tw = targetWeekForToday()
                    if (!userPickedWeek) week = tw
                    val d = cache[week] ?: api.fetchWeek(m, week).also { cache[week] = it }
                    renderWeek(d)
                    refreshToday()
                    loadProfile()
                    if (force) toast("已刷新")
                    ok = true
                } catch (e: Exception) {
                    attempt++
                    if (attempt < 2 && silentLogin()) continue
                    toast("同步失败：${friendly(e)}")
                    cache[week]?.let { renderWeek(it) }
                }
            }
            progress.visibility = View.GONE
            if (!ok && Creds.read(this@MainActivity).all { it.isBlank() }) {
                toast("登录已失效，请重新登录")
                backToLogin()
            }
        }
    }

    /** 会话过期时用保存的账号静默重登 */
    private suspend fun silentLogin(): Boolean {
        val c = Creds.read(this)
        if (c.any { it.isBlank() }) return false
        return try {
            api.login(c[0], c[1], c[2], c[3])
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun friendly(e: Exception): String {
        val msg = e.message ?: ""
        return if (msg.contains("DOCTYPE") || msg.contains("JSONObject") || msg.contains("JSON")) {
            "会话已过期，请重新登录"
        } else msg.ifEmpty { "网络异常" }
    }

    // ---------------- 周课表 ----------------

    private fun showWeek() {
        val m = meta ?: return
        tvWeek.text = getString(R.string.week_fmt, week)
        cache[week]?.let { renderWeek(it); return }
        api.cachedWeek(m, week)?.let { cache[week] = it; renderWeek(it); return }
        progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val d = api.fetchWeek(m, week)
                cache[week] = d
                if (d.week == week) renderWeek(d)
            } catch (e: SessionExpiredException) {
                toast("登录已失效，请重新登录"); backToLogin()
            } catch (e: Exception) {
                toast("第 $week 周加载失败：${friendly(e)}")
                tvEmpty.visibility = View.VISIBLE
            } finally {
                progress.visibility = View.GONE
            }
        }
    }

    private fun renderWeek(d: TimetableData) {
        tvWeek.text = getString(R.string.week_fmt, d.week)
        val colors = CourseColors.assign(this, d.items.map { it.name })
        weekGrid.setData(d, d.week == targetWeekForToday(), colors)
        tvEmpty.visibility = if (d.items.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showDetail(item: CourseItem) {
        val (from, to) = TimetableSpec.span(item.startTime, item.endTime)
        AlertDialog.Builder(this)
            .setTitle(item.name)
            .setMessage(
                "教师：${item.teacher}\n" +
                        "地点：${item.location}\n" +
                        "时间：周${"一二三四五六日"[item.day - 1]} ${TimetableSpec.labelFor(from, to)} ${item.startTime}-${item.endTime}\n" +
                        "总周次：${item.weeks.sorted().joinToString(",")}"
            )
            .setPositiveButton("好", null)
            .show()
    }

    // ---------------- 当日课表 ----------------

    private fun todayWeekday(): Int =
        when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4; Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7; else -> 1
        }

    private fun todayDate(): String {
        val c = Calendar.getInstance()
        return "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日 " +
                "周${"一二三四五六日"[todayWeekday() - 1]}"
    }

    private fun buildToday(d: TimetableData?) {
        if (d == null) return
        pageToday.findViewById<TextView>(R.id.tvTodayDate).text = todayDate()
        val doy = SimpleDateFormat("D", Locale.CHINA).format(Date()).toIntOrNull() ?: 0
        pageToday.findViewById<TextView>(R.id.tvTodayQuote).text = quotes[doy % quotes.size]

        val list = pageToday.findViewById<LinearLayout>(R.id.todayList)
        list.removeAllViews()

        val today = todayWeekday()
        val todays = d.items.filter { it.day == today }
        val slots = arrayOfNulls<CourseItem>(9)
        for (c in todays) {
            val (f, t) = TimetableSpec.span(c.startTime, c.endTime)
            for (p in f..t) if (p in 1..8) slots[p] = c
        }
        val colors = CourseColors.assign(this, d.items.map { it.name })

        addSection(list, "上午课程")
        addRange(list, 1, 4, slots, colors)
        addSection(list, "下午课程")
        addRange(list, 5, 8, slots, colors)
    }

    /**
     * 今天属于第几周。
     * 不信任服务器的 nowWeek（它会被每次课表请求改写成"你请求的那一周"），
     * 而是拿任意一份已缓存课表的真实日期当锚点，按天数差推算。
     */
    private fun targetWeekForToday(): Int {
        val m = meta ?: return week
        val anchorEntry = cache.entries.minByOrNull { it.key } ?: return m.nowWeek
        val monday = anchorEntry.value.dates.firstOrNull() ?: return m.nowWeek
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
        return try {
            val a = fmt.parse(monday)!!.time
            val t = fmt.parse(fmt.format(Date()))!!.time
            val days = Math.floorDiv(t - a, 86400000L).toInt()
            (anchorEntry.key + Math.floorDiv(days, 7)).coerceIn(1, m.maxWeek)
        } catch (e: Exception) {
            m.nowWeek
        }
    }

    private fun refreshToday() {
        val m = meta ?: return
        lifecycleScope.launch {
            try {
                val tw = targetWeekForToday()
                val d = cache[tw] ?: api.fetchWeek(m, tw).also { cache[tw] = it }
                buildToday(d)
            } catch (e: Exception) {
                buildToday(cache[week])
            }
        }
    }

    private fun addSection(parent: LinearLayout, title: String) {
        val tv = TextView(this)
        tv.text = title
        tv.setTextColor(Color.parseColor("#8A8F9C"))
        tv.textSize = 12f
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = (22 * resources.displayMetrics.density).toInt()
        lp.bottomMargin = (6 * resources.displayMetrics.density).toInt()
        tv.layoutParams = lp
        parent.addView(tv)
    }

    private fun addRange(
        parent: LinearLayout, from: Int, to: Int,
        slots: Array<CourseItem?>, colors: Map<String, Int>
    ) {
        var p = from
        while (p <= to) {
            val c = slots[p]
            var end = p
            while (end + 1 <= to && slots[end + 1] == c) end++
            addRow(parent, p, end, c, colors)
            p = end + 1
        }
    }

    private fun addRow(
        parent: LinearLayout, from: Int, to: Int,
        c: CourseItem?, colors: Map<String, Int>
    ) {
        val row = layoutInflater.inflate(R.layout.item_today, parent, false)
        val tvStart = row.findViewById<TextView>(R.id.rowStart)
        val tvEnd = row.findViewById<TextView>(R.id.rowEnd)
        val tvName = row.findViewById<TextView>(R.id.rowName)
        val tvSub = row.findViewById<TextView>(R.id.rowSub)
        val tvStatus = row.findViewById<TextView>(R.id.rowStatus)
        val bar = row.findViewById<View>(R.id.rowBar)
        val bell = row.findViewById<ImageView>(R.id.rowBell)

        tvStart.text = TimetableSpec.periods[from - 1].start
        tvEnd.text = TimetableSpec.periods[to - 1].end

        if (c == null) {
            tvName.text = "空闲"
            tvName.setTextColor(Color.parseColor("#4E545F"))
            tvSub.text = TimetableSpec.labelFor(from, to)
            tvStatus.text = ""
            bar.setBackgroundColor(Color.parseColor("#1B1E26"))
            bell.visibility = View.GONE
        } else {
            tvName.text = c.name
            tvName.setTextColor(Color.parseColor("#E8EAF0"))
            tvSub.text = "${TimetableSpec.labelFor(from, to)} | ${shortLoc(c.location)} | ${c.teacher}"
            tvStatus.text = statusText(c)
            bar.setBackgroundColor(CourseColors.accentOf(c.name, colors))
            bell.visibility = View.VISIBLE
            bindBell(bell, c)
        }
        parent.addView(row)
    }

    private fun shortLoc(loc: String): String {
        val m = Regex("^([\\u4e00-\\u9fa5A-Za-z]*\\d*[-]{1,2}\\d+[A-Za-z]?)").find(loc)
        return m?.groupValues?.get(1)?.replace("--", "-") ?: loc
    }

    private fun colorFor(name: String): Int {
        val colors = intArrayOf(
            Color.parseColor("#8F7DFF"), Color.parseColor("#4FC3E8"), Color.parseColor("#FF9A6B"),
            Color.parseColor("#5FD99A"), Color.parseColor("#D48DFF"), Color.parseColor("#F2C94C"),
            Color.parseColor("#7FB2FF")
        )
        return colors[Math.abs(name.hashCode()) % colors.size]
    }

    private fun statusText(c: CourseItem): String {
        val now = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date())
        return when {
            now > c.endTime -> "已结束"
            now >= c.startTime -> "进行中"
            else -> "未开始"
        }
    }

    private fun bindBell(bell: ImageView, c: CourseItem) {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())
        val key = Reminders.key(date, c)
        val on = Reminders.isOn(this, key)
        bell.setImageResource(if (on) R.drawable.ic_bell_on else R.drawable.ic_bell_off)
        bell.setColorFilter(if (on) Color.parseColor("#F2C94C") else Color.parseColor("#5B616E"))
        bell.setOnClickListener {
            if (Reminders.isOn(this, key)) {
                Reminders.setOn(this, key, false)
                Reminders.cancel(this, key)
                bell.setImageResource(R.drawable.ic_bell_off)
                bell.setColorFilter(Color.parseColor("#5B616E"))
                toast("已关闭提醒")
            } else {
                enableReminder(bell, c, date, key)
            }
        }
    }

    private fun enableReminder(bell: ImageView, c: CourseItem, date: String, key: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            toast("请先允许通知，然后再点一次铃铛")
            return
        }
        val trigger = triggerTime(date, c.startTime)
        if (trigger == null) {
            toast("这节课已经开始了，来不及提醒")
            return
        }
        Reminders.setOn(this, key, true)
        Reminders.schedule(
            this, key, trigger,
            "10 分钟后上课：${c.name}",
            "${c.startTime} 在 ${c.location}，老师：${c.teacher}"
        )
        bell.setImageResource(R.drawable.ic_bell_on)
        bell.setColorFilter(Color.parseColor("#F2C94C"))
        toast("已设置：上课前 10 分钟提醒")
    }

    private fun triggerTime(date: String, start: String): Long? {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
        val t = runCatching { fmt.parse("$date $start")!!.time }.getOrNull() ?: return null
        val at = t - 10 * 60 * 1000
        return if (at > System.currentTimeMillis() + 5000) at else null
    }

    // ---------------- 个人信息 ----------------

    private fun loadProfile() {
        if (!api.hasSession()) return
        lifecycleScope.launch {
            try {
                val p = api.fetchProfile()
                pageProfile.findViewById<TextView>(R.id.tvAvatar).text = p.name.take(1)
                pageProfile.findViewById<TextView>(R.id.tvName).text = p.name
                pageProfile.findViewById<TextView>(R.id.tvStudentId).text = "学号 ${p.studentId}"
                pageProfile.findViewById<TextView>(R.id.tvClass).text = "班级　${p.className}"
                pageProfile.findViewById<TextView>(R.id.tvMajor).text = "专业　${p.major}"
                pageProfile.findViewById<TextView>(R.id.tvAcademy).text = "学院　${p.academy}"
                pageProfile.findViewById<TextView>(R.id.tvGrade).text = "年级　${p.grade} 级"
                pageProfile.findViewById<TextView>(R.id.tvProfileHint).text = ""
            } catch (e: Exception) {
                pageProfile.findViewById<TextView>(R.id.tvProfileHint).text = "资料加载失败：${friendly(e)}"
            }
        }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("退出登录")
            .setMessage("退出后需要重新输入 VPN 和学号密码，确定吗？")
            .setPositiveButton("退出") { _, _ ->
                api.reset()
                Creds.clear(this)
                Cache.clearAll(this)
                backToLogin()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun backToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
