package com.wgxy.kb

/** 一门课（一个时间块） */
data class CourseItem(
    val name: String,
    val teacher: String,
    val location: String,
    val day: Int,            // 1..7 周一..周日
    val block: String,       // 第三四节
    val startTime: String,   // 10:20
    val endTime: String,     // 11:50
    val weeks: Set<Int>      // 上课周次
)

/** 某一周的课表 */
data class TimetableData(
    val week: Int,
    val semester: String,
    val dates: List<String>, // 7 个 yyyy-MM-dd，就是这一周
    val items: List<CourseItem>
)

/** 学期/周次等元信息 */
data class Meta(
    val semesterId: String,   // 2026-2027-1
    val semesterName: String, // 2026-2027学年第一学期
    val nowWeek: Int,
    val maxWeek: Int,
    val jcmsId: String        // 节次模式 id
)

class SessionExpiredException(msg: String = "登录已失效") : Exception(msg)
class LoginFailedException(msg: String) : Exception(msg)

/** 个人信息（来自 /njwhd/student/my） */
data class Profile(
    val name: String,
    val studentId: String,
    val className: String,
    val major: String,
    val academy: String,
    val grade: String
)
