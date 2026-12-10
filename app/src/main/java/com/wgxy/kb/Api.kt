package com.wgxy.kb

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.spec.RSAPublicKeySpec
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher

object Endpoints {
    val AT: String get() = School.gatewayHost
    val MJW: String get() = School.eduHost
    val SSO: String get() = School.ssoHost
    val CAS_SERVICE: String get() = School.casService
    const val Q = "clientType=SDPBrowserClient&platform=Windows&lang=zh-CN"
}

class WgxyApi(private val ctx: Context) {

    private val prefs = ctx.getSharedPreferences("cookies", Context.MODE_PRIVATE)
    private val jar = PersistCookieJar(prefs)

    private val client = OkHttpClient.Builder()
        .cookieJar(jar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json;charset=UTF-8".toMediaType()
    private val formType = "application/x-www-form-urlencoded".toMediaType()

    var token: String
        get() = prefs.getString("token", "") ?: ""
        private set(v) { prefs.edit().putString("token", v).apply() }

    fun hasSession(): Boolean = token.isNotEmpty()

    fun reset() {
        jar.clear()
        token = ""
    }

    // ---------------- 基础请求 ----------------

    private fun exec(req: Request): String {
        client.newCall(req).execute().use { resp ->
            return resp.body?.string() ?: ""
        }
    }

    private fun get(url: String, headers: Map<String, String> = emptyMap()): String {
        val b = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> b.header(k, v) }
        return exec(b.build())
    }

    private fun post(
        url: String,
        body: RequestBody = "".toRequestBody(formType),
        headers: Map<String, String> = emptyMap()
    ): String {
        val b = Request.Builder().url(url).post(body)
        headers.forEach { (k, v) -> b.header(k, v) }
        return exec(b.build())
    }

    private fun postWithToken(url: String): String {
        val out = post(url, "".toRequestBody(formType), mapOf("token" to token, "X-Requested-With" to "XMLHttpRequest"))
        if (out.contains("\"code\":\"401\"") || out.contains("请先登录")) throw SessionExpiredException()
        return out
    }

    private fun rid(): String {
        val bytes = ByteArray(4)
        java.security.SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    // ---------------- 登录 ----------------

    suspend fun login(
        vpnUser: String,
        vpnPass: String,
        casUser: String,
        casPass: String,
        onStep: (String) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        reset()

        // --- ⓪ 入口判定：能直连就先跳网关（校园网 / 校园卡 / 校内 IP） ---
        val noGateway = School.gatewayType == "none"
        onStep("正在检测网络环境…")
        val direct = noGateway || isDirectReachable()
        if (noGateway) onStep("无需 VPN，直连教务系统")
        else if (direct) onStep("检测到校园网络，跳过 VPN 登录")

        // --- ① aTrust 网关（仅在无法直连时进行） ---
        if (!direct) {
        onStep("正在连接 VPN 网关…")
        val cfgRaw = get(
            "${Endpoints.AT}/passport/v1/public/authConfig?${Endpoints.Q}&needTicket=1",
            mapOf("x-csrf-token" to "auto", "x-sdp-traceid" to rid())
        )
        val cfg = JSONObject(cfgRaw)
        if (cfg.optInt("code", -1) != 0) throw LoginFailedException("网关无响应：${cfg.optString("message")}")
        val data = cfg.getJSONObject("data")
        val csrf = data.getJSONObject("security").getString("csrfToken")
        val rand = data.getString("antiReplayRand")
        val pubHex = data.getString("pubKey")
        val pubExp = data.getString("pubKeyExp")
        val deviceId = sha256Hex("wgxy-kb-" + System.currentTimeMillis())

        val encPwd = rsaEncryptHex("${vpnPass}_$rand", pubHex, pubExp)

        onStep("正在登录 VPN（$vpnUser）…")
        val loginBody = JSONObject()
            .put("username", "$vpnUser@local")
            .put("password", encPwd)
            .put("rememberPwd", "0")
            .toString()
        val loginRes = JSONObject(
            post(
                "${Endpoints.AT}/passport/v1/auth/psw?${Endpoints.Q}",
                loginBody.toRequestBody(jsonType),
                mapOf(
                    "x-csrf-token" to csrf,
                    "x-sdp-traceid" to rid(),
                    "x-sdp-env" to android.util.Base64.encodeToString(
                        JSONObject().put("deviceId", deviceId).toString().toByteArray(),
                        android.util.Base64.NO_WRAP
                    ),
                    "Referer" to "${Endpoints.AT}/portal/"
                )
            )
        )
        if (loginRes.optInt("code", -1) != 0) {
            throw LoginFailedException("VPN 登录失败：${loginRes.optString("message")}")
        }
        val ticket = loginRes.getJSONObject("data").optString("ticket")

        // reportEnv（缺这步 authCheck 会报“操作异常”）
        onStep("正在建立会话…")
        val envBody = JSONObject()
            .put("ticket", ticket)
            .put("deviceId", deviceId)
            .put(
                "env",
                JSONObject().put(
                    "endpoint",
                    JSONObject().put("device_id", deviceId)
                        .put("device", JSONObject().put("type", "browser"))
                )
            )
            .toString()
        post(
            "${Endpoints.AT}/controller/v1/public/reportEnv?${Endpoints.Q}",
            envBody.toRequestBody(jsonType),
            mapOf("x-csrf-token" to csrf, "x-sdp-traceid" to rid())
        )
        val check = JSONObject(
            get(
                "${Endpoints.AT}/passport/v1/auth/authCheck?${Endpoints.Q}",
                mapOf("x-csrf-token" to csrf, "x-sdp-traceid" to rid())
            )
        )
        if (check.optInt("code", -1) != 0) {
            throw LoginFailedException("VPN 认证失败：${check.optString("message")}")
        }
        }

        // --- ② 打通各子域代理 ---
        onStep(if (direct) "正在连接教务系统…" else "正在打通校园代理…")
        runCatching { get("${Endpoints.MJW}/") }
        runCatching { get("${Endpoints.SSO}/") }

        // --- ③ CAS 统一身份认证 ---
        onStep("正在登录统一身份认证…")
        val casUrl = "${Endpoints.SSO}/cas/login?service=${Endpoints.CAS_SERVICE}"
        val page = get(casUrl)
        val execution = (Regex("name=\"execution\"\\s+value=\"([^\"]+)\"").find(page)
            ?: Regex("name=\"execution\"[^>]*value=\"([^\"]+)\"").find(page))
            ?.groupValues?.get(1) ?: ""
        val form = FormBody.Builder()
            .add("username", casUser)
            .add("password", casPass)
            .add("_eventId", "submit")
            .add("geolocation", "")
            .add("execution", execution)
            .build()
        val casBody = post(casUrl, form, mapOf("Referer" to casUrl))
        if (casBody.contains("账号或密码错误") || casBody.contains("用户名或密码错误") ||
            casBody.contains("密码错误") || casBody.contains("用户不存在")
        ) {
            throw LoginFailedException("学号或密码错误")
        }
        if (casBody.contains("id=\"password\"") && casBody.contains("name=\"execution\"")) {
            throw LoginFailedException("统一身份认证未通过，请检查学号/密码")
        }

        // --- ④ 教务 SSO 换 token ---
        onStep("正在进入教务系统…")
        val ssoHtml = get("${Endpoints.MJW}${School.apiBase}/loginSso")
        val tk = Regex("token=([A-Za-z0-9._\\-]+)").find(ssoHtml)?.groupValues?.get(1)
            ?: throw LoginFailedException("教务单点登录失败（未拿到 token）")
        token = tk
    }

    /**
     * 探测能否不经过 VPN 网关直接访问教务系统。
     * 校园网 / 校园卡 / 校内 IP 白名单下通常可以，此时无需登录 aTrust。
     */
    private fun isDirectReachable(): Boolean {
        return try {
            val probe = client.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .connectTimeout(3, TimeUnit.SECONDS)
                .readTimeout(3, TimeUnit.SECONDS)
                .callTimeout(5, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder()
                .url("${Endpoints.MJW}${School.directProbePath}")
                .header("Accept", "application/json")
                .get()
                .build()
            probe.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                resp.code == 200 && body.trimStart().startsWith("{") && !body.contains("aTrust")
            }
        } catch (e: Exception) {
            false
        }
    }

    // ---------------- 元信息 ----------------

    suspend fun fetchMeta(): Meta = withContext(Dispatchers.IO) {
        val termRaw = postWithToken("${Endpoints.MJW}${School.apiBase}/currentTerm")
        val term = runCatching {
            JSONObject(termRaw).getJSONArray("data").getJSONObject(0)
        }.getOrNull()
        val semesterId = term?.optString("semesterId").orEmpty()
        val semesterName = term?.optString("semesterName").orEmpty()

        val weekRaw = postWithToken("${Endpoints.MJW}${School.apiBase}/teachingWeek")
        val wj = JSONObject(weekRaw)
        val nowWeek = wj.optInt("nowWeek", 1)
        val maxWeek = wj.optJSONArray("data")?.length() ?: 20

        val jcmsRaw = postWithToken("${Endpoints.MJW}${School.apiBase}/Get_sjkbms")
        val jcmsId = runCatching {
            JSONObject(jcmsRaw).getJSONArray("data").getJSONObject(0).optString("kbjcmsid")
        }.getOrDefault("")

        val meta = Meta(semesterId, semesterName, nowWeek, maxWeek, jcmsId)
        Cache.putMeta(
            ctx,
            JSONObject()
                .put("semesterId", semesterId)
                .put("semesterName", semesterName)
                .put("nowWeek", nowWeek)
                .put("maxWeek", maxWeek)
                .put("jcmsId", jcmsId)
                .toString()
        )
        meta
    }

    fun cachedMeta(): Meta? {
        val raw = Cache.getMeta(ctx) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            Meta(
                o.optString("semesterId"),
                o.optString("semesterName"),
                o.optInt("nowWeek", 1),
                o.optInt("maxWeek", 20),
                o.optString("jcmsId")
            )
        }.getOrNull()
    }

    // ---------------- 某一周的课表 ----------------

    suspend fun fetchWeek(meta: Meta, week: Int): TimetableData = withContext(Dispatchers.IO) {
        val url = "${Endpoints.MJW}${School.apiBase}/student/curriculum" +
                "?xnxq01id=${URLEncoder.encode(meta.semesterId, "UTF-8")}" +
                "&kbjcmsid=${URLEncoder.encode(meta.jcmsId, "UTF-8")}" +
                "&week=$week"
        val raw = postWithToken(url)
        Cache.putWeek(ctx, meta.semesterId, week, raw)
        parseWeek(raw, meta.semesterName, week)
    }

    fun cachedWeek(meta: Meta, week: Int): TimetableData? {
        val raw = Cache.getWeek(ctx, meta.semesterId, week) ?: return null
        return runCatching { parseWeek(raw, meta.semesterName, week) }.getOrNull()
    }

    // ---------------- 个人信息 ----------------

    suspend fun fetchProfile(): Profile = withContext(Dispatchers.IO) {
        val raw = postWithToken("${Endpoints.MJW}${School.apiBase}/student/my")
        val root = JSONObject(raw)
        val o = root.getJSONArray("data").getJSONObject(0)
        Profile(
            name = o.optString("name"),
            studentId = o.optString("studentID"),
            className = o.optString("className"),
            major = o.optString("majorName"),
            academy = o.optString("academy"),
            grade = o.optString("inGrade")
        )
    }

    private fun parseWeek(raw: String, semester: String, week: Int): TimetableData {
        val root = JSONObject(raw)
        if (root.optString("code") == "401") throw SessionExpiredException()
        val data = root.getJSONArray("data").getJSONObject(0)

        val items = ArrayList<CourseItem>()
        val arr: JSONArray = data.optJSONArray("item") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val classTime = o.optString("classTime")
            val day = classTime.firstOrNull()?.digitToIntOrNull() ?: 0
            if (day !in 1..7) continue
            val weeks = o.optString("classWeekDetails")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toSet()
            items.add(
                CourseItem(
                    name = prettyCourseName(o.optString("courseName")),
                    teacher = o.optString("teacherName"),
                    location = o.optString("location"),
                    day = day,
                    block = o.optString("maxClassTime"),
                    startTime = o.optString("startTime"),
                    endTime = o.optString("endTIme").ifEmpty { o.optString("endTime") },
                    weeks = weeks
                )
            )
        }

        val dates = ArrayList<String>()
        val darr = data.optJSONArray("date")
        if (darr != null) for (i in 0 until darr.length()) dates.add(darr.getJSONObject(i).optString("mxrq"))

        return TimetableData(week, semester, dates, items)
    }

    // ---------------- 工具 ----------------

    private fun sha256Hex(s: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private fun rsaEncryptHex(plain: String, pubHex: String, pubExp: String): String {
        val modulus = BigInteger(pubHex, 16)
        val exponent = BigInteger(pubExp.trim().let { if (it.matches(Regex("[0-9]+"))) it else "65537" }, 10)
        val spec = RSAPublicKeySpec(modulus, exponent)
        val key = KeyFactory.getInstance("RSA").generatePublic(spec)
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val out = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return out.joinToString("") { "%02x".format(it) }
    }
}

/** 日期工具 */
object Dates {
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)

    fun shift(date: String, days: Int): String = runCatching {
        val d = fmt.parse(date)!!
        val c = Calendar.getInstance()
        c.time = d
        c.add(Calendar.DAY_OF_MONTH, days)
        fmt.format(c.time)
    }.getOrDefault(date)

    /** 2026-11-30 -> 11/30 */
    fun short(date: String): String = runCatching {
        val parts = date.split("-")
        "${parts[1].toInt()}/${parts[2].toInt()}"
    }.getOrDefault(date)
}
