package com.wgxy.kb

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import org.json.JSONObject
import java.security.MessageDigest

/**
 * 把 OkHttp 的 cookie 持久化到 SharedPreferences，
 * 这样下次启动不用重新登录（会话没过期的话）。
 */
class PersistCookieJar(private val prefs: SharedPreferences) : CookieJar {

    private val store = HashMap<String, MutableMap<String, String>>() // domain -> name -> value

    init {
        runCatching {
            val raw = prefs.getString(KEY, "{}") ?: "{}"
            val o = JSONObject(raw)
            o.keys().forEach { domain ->
                val m = HashMap<String, String>()
                val sub = o.getJSONObject(domain)
                sub.keys().forEach { k -> m[k] = sub.getString(k) }
                store[domain] = m
            }
        }
    }

    @Synchronized
    private fun persist() {
        runCatching {
            val o = JSONObject()
            store.forEach { (d, m) ->
                val sub = JSONObject()
                m.forEach { (k, v) -> sub.put(k, v) }
                o.put(d, sub)
            }
            prefs.edit().putString(KEY, o.toString()).apply()
        }
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        cookies.forEach { c ->
            store.getOrPut(c.domain) { HashMap() }[c.name] = c.value
        }
        persist()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val host = url.host
        val out = ArrayList<Cookie>()
        store.forEach { (domain, map) ->
            if (host == domain || host.endsWith(".$domain")) {
                map.forEach { (name, value) ->
                    val b = Cookie.Builder().name(name).value(value).path("/")
                    if (domain.startsWith(".")) b.domain(domain.substring(1)) else b.domain(domain)
                    runCatching { out.add(b.build()) }
                }
            }
        }
        return out
    }

    @Synchronized
    fun clear() {
        store.clear()
        prefs.edit().remove(KEY).apply()
    }

    companion object {
        private const val KEY = "jar"
    }
}

/** 账号密码本地存储（App 私有目录，做了简单混淆） */
object Creds {
    private const val NAME = "creds"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun save(ctx: Context, vpnUser: String, vpnPass: String, casUser: String, casPass: String) {
        prefs(ctx).edit()
            .putString("vpnUser", obf(vpnUser))
            .putString("vpnPass", obf(vpnPass))
            .putString("casUser", obf(casUser))
            .putString("casPass", obf(casPass))
            .putBoolean("remember", true)
            .apply()
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().clear().apply()
    }

    fun read(ctx: Context): Array<String> {
        val p = prefs(ctx)
        return arrayOf(
            deobf(p.getString("vpnUser", "") ?: ""),
            deobf(p.getString("vpnPass", "") ?: ""),
            deobf(p.getString("casUser", "") ?: ""),
            deobf(p.getString("casPass", "") ?: "")
        )
    }

    fun remember(ctx: Context): Boolean = prefs(ctx).getBoolean("remember", true)

    private fun key(ctx: Context) = "wgxy-kb-2026"

    private fun obf(s: String): String {
        if (s.isEmpty()) return ""
        val k = "wgxy-kb-2026"
        val bytes = s.toByteArray(Charsets.UTF_8)
        for (i in bytes.indices) bytes[i] = (bytes[i].toInt() xor k[i % k.length].code).toByte()
        return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    }

    private fun deobf(s: String): String {
        if (s.isEmpty()) return ""
        val k = "wgxy-kb-2026"
        return runCatching {
            val bytes = android.util.Base64.decode(s, android.util.Base64.NO_WRAP)
            for (i in bytes.indices) bytes[i] = (bytes[i].toInt() xor k[i % k.length].code).toByte()
            String(bytes, Charsets.UTF_8)
        }.getOrDefault("")
    }
}

/** 本地缓存：元信息 + 每周课表原始 JSON */
object Cache {
    private const val NAME = "cache"
    private const val META = "meta"

    private fun p(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun putMeta(ctx: Context, json: String) = p(ctx).edit().putString(META, json).apply()
    fun getMeta(ctx: Context): String? = p(ctx).getString(META, null)

    private fun weekKey(semester: String, week: Int) = "w_${semester}_$week"

    fun putWeek(ctx: Context, semester: String, week: Int, raw: String) =
        p(ctx).edit().putString(weekKey(semester, week), raw).apply()

    fun getWeek(ctx: Context, semester: String, week: Int): String? =
        p(ctx).getString(weekKey(semester, week), null)

    fun clearAll(ctx: Context) = p(ctx).edit().clear().apply()
}
