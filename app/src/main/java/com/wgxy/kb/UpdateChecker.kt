package com.wgxy.kb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 通过 Gitee Releases 检查更新。
 * 只有用户主动点「检查更新」时才会调用。
 */
object UpdateChecker {

    // Gitee 仓库，改这里就能换发布地址
    const val GITEE_OWNER = "yuri4477"
    const val GITEE_REPO = "wugongzhi-kebiao"

    val releasesPage: String get() = "https://gitee.com/$GITEE_OWNER/$GITEE_REPO/releases"

    data class Info(
        val tag: String,
        val notes: String,
        val downloadUrl: String?,
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun latest(): Info = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://gitee.com/api/v5/repos/$GITEE_OWNER/$GITEE_REPO/releases/latest")
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val o = JSONObject(body)
            val tag = o.optString("tag_name").ifEmpty { o.optString("name") }
            val notes = o.optString("body")
                .replace(Regex("[#*`>]"), "")
                .replace(Regex("\\r"), "")
                .trim()
            var url: String? = null
            val assets = o.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    if (a.optString("name").endsWith(".apk", true)) {
                        url = a.optString("browser_download_url").ifEmpty { null }
                        break
                    }
                }
            }
            Info(tag, notes, url)
        }
    }

    /** tag 是否比当前版本新，例如 1.9 vs v1.10 */
    fun isNewer(current: String, tag: String): Boolean {
        fun nums(s: String) = Regex("\\d+").findAll(s).map { it.value.toInt() }.toList()
        val a = nums(current)
        val b = nums(tag)
        if (b.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return y > x
        }
        return false
    }
}
