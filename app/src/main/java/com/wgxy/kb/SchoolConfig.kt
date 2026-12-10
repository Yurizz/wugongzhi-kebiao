package com.wgxy.kb

/**
 * 学校专属配置。
 *
 * 换成别的学校时，**只改这个文件**（以及 strings.xml 里的应用名）。
 * 其余代码（登录流程、课表渲染、缓存、提醒、手势）都与学校无关。
 */
object School {

    // ---------- 基本信息 ----------

    /** 学校全名，显示在登录页副标题 */
    const val displayName = "武汉工程职业技术学院"

    /** 应用名，同时改 strings.xml 的 app_name 保持一致 */
    const val appName = "武工职院课表"

    // ---------- 域名 ----------

    /** 网关地址；gatewayType = "none" 时留空即可 */
    const val gatewayHost = "https://vpn.wgxy.edu.cn"

    /** 统一身份认证地址 */
    const val ssoHost = "https://sso.wgxy.edu.cn"

    /** 教务系统地址 */
    const val eduHost = "https://mjw.wgxy.edu.cn"

    // ---------- 入口与认证 ----------

    /**
     * 网关类型：
     *  - "atrust" 深信服 aTrust（本文档默认实现）
     *  - "none"   无需网关，直接访问教务系统
     */
    const val gatewayType = "atrust"

    /** CAS 登录成功后的回跳地址（URL 编码形式），换学校要改 */
    const val casService = "https%3A%2F%2Fmy.wgxy.edu.cn%2F"

    /** 用于判断"能否不经过网关直连"的探测路径 */
    const val directProbePath = "/serverconfig.json?sf_request_type=ajax"

    // ---------- 教务接口 ----------

    /** 接口前缀，正方新版一般是 /njwhd */
    const val apiBase = "/njwhd"

    const val apiLoginSso = "/loginSso"
    const val apiTerm = "/currentTerm"
    const val apiWeek = "/teachingWeek"
    const val apiJcms = "/Get_sjkbms"
    const val apiTimetable = "/student/curriculum"
    const val apiProfile = "/student/my"
}
