package com.wgxy.kb

/**
 * 课名清洗：去掉括号内容与阿拉伯数字，只用于显示。
 * 例如「劳动素养（2）」→「劳动素养」，「主题班会3」→「主题班会」。
 */
private val BRACKET = Regex("[（(\\[【][^）)\\]】]*[）)\\]】]")
private val ARABIC = Regex("[0-9０-９]+")

fun prettyCourseName(raw: String): String {
    val cleaned = raw
        .replace(BRACKET, "")
        .replace(ARABIC, "")
        .trim()
    return cleaned.ifEmpty { raw.trim() }
}
