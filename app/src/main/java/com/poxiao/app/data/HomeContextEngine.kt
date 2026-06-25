package com.poxiao.app.data

import android.content.Context
import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONObject

/**
 * 首页情境感知引擎 —— 根据时间、课表、学习状态动态调整首页展示。
 *
 * ## 设计理念
 * 首页不是静态的，而是能感知用户当前情境的"活"界面。
 * 早上打开看到今日课表，晚上打开看到今日总结，考试周看到倒计时。
 *
 * ## 情境维度
 * 1. 时间段：早晨(6-9) / 上午(9-12) / 中午(12-14) / 下午(14-18) / 晚上(18-22) / 深夜(22-6)
 * 2. 课表状态：有课 / 没课
 * 3. 待办状态：有逾期 / 有剩余 / 全部完成
 * 4. 修仙等级：影响问候语中的称号
 *
 * @param context Android Context，用于读取 SharedPreferences
 */
class HomeContextEngine(context: Context) {

    private val schedulePrefs = PreferencesManager.scheduleCache
    private val todoPrefs = PreferencesManager.todoBoard
    private val focusPrefs = PreferencesManager.focusBridge
    private val vocabPrefs = PreferencesManager.vocabStore
    private val gamificationPrefs = PreferencesManager.gamificationState

    /**
     * 生成当前情境问候语。
     * 在 HomeScreen 的 remember 块中调用，返回值传给 HomeWelcomeCard。
     */
    fun buildGreeting(): String {
        val now = LocalTime.now()
        val today = LocalDate.now()
        val dayOfWeek = today.dayOfWeek.value

        val timePeriod = classifyTimePeriod(now)
        val todayCourses = loadTodayCourses(dayOfWeek)
        val todoPending = loadTodoPending()
        val gamificationLevel = loadGamificationLevel()

        return buildGreeting(timePeriod, todayCourses, todoPending, gamificationLevel)
    }

    // ── 时间段分类 ──

    private fun classifyTimePeriod(time: LocalTime): TimePeriod {
        return when {
            time.isBefore(LocalTime.of(6, 0)) -> TimePeriod.LATE_NIGHT
            time.isBefore(LocalTime.of(9, 0)) -> TimePeriod.MORNING
            time.isBefore(LocalTime.of(12, 0)) -> TimePeriod.FORENOON
            time.isBefore(LocalTime.of(14, 0)) -> TimePeriod.NOON
            time.isBefore(LocalTime.of(18, 0)) -> TimePeriod.AFTERNOON
            time.isBefore(LocalTime.of(22, 0)) -> TimePeriod.EVENING
            else -> TimePeriod.LATE_NIGHT
        }
    }

    // ── 课表数据 ──

    private fun loadTodayCourses(dayOfWeek: Int): List<CourseSlot> {
        val raw = schedulePrefs.getString("schedule_cache_v1", "").orEmpty()
        if (raw.isBlank()) return emptyList()

        return try {
            val json = JSONObject(raw)
            val weekSchedule = json.optJSONObject("weekSchedule") ?: return emptyList()
            val courses = weekSchedule.optJSONArray("courses") ?: return emptyList()

            // 构建 majorIndex → 时间映射
            val timeSlots = weekSchedule.optJSONArray("timeSlots")
            val timeMap = mutableMapOf<Int, Pair<Int, Int>>()
            if (timeSlots != null) {
                for (i in 0 until timeSlots.length()) {
                    val slot = timeSlots.optJSONObject(i) ?: continue
                    val major = slot.optInt("majorIndex", -1)
                    val range = slot.optString("timeRange", "") // "08:00-08:45"
                    val start = range.split("-").firstOrNull()?.trim()
                    if (major >= 0 && start != null && start.contains(":")) {
                        val parts = start.split(":")
                        timeMap[major] = parts[0].toInt() to parts[1].toInt()
                    }
                }
            }

            val todaySlots = mutableListOf<CourseSlot>()
            for (i in 0 until courses.length()) {
                val course = courses.optJSONObject(i) ?: continue
                val dow = course.optInt("dayOfWeek", -1)
                if (dow != dayOfWeek) continue
                val major = course.optInt("majorIndex", 0)
                val time = timeMap[major]
                todaySlots.add(CourseSlot(
                    name = course.optString("courseName", ""),
                    startHour = time?.first ?: 0,
                    startMinute = time?.second ?: 0,
                ))
            }
            todaySlots.sortedBy { it.startHour * 60 + it.startMinute }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ── 待办统计 ──

    private fun loadTodoPending(): Int {
        val raw = todoPrefs.getString("todo_tasks", "").orEmpty()
        if (raw.isBlank()) return 0

        return try {
            val array = JSONArray(raw)
            var pending = 0
            for (i in 0 until array.length()) {
                val task = array.optJSONObject(i) ?: continue
                if (!task.optBoolean("done")) pending++
            }
            pending
        } catch (e: Exception) {
            0
        }
    }

    // ── 修仙等级 ──

    private fun loadGamificationLevel(): Int {
        return try {
            val raw = gamificationPrefs.getString("gamification_state", null)
            if (raw != null) {
                JSONObject(raw).optInt("level", 1)
            } else {
                1
            }
        } catch (e: Exception) {
            1
        }
    }

    // ── 问候语生成 ──

    private fun buildGreeting(
        timePeriod: TimePeriod,
        courses: List<CourseSlot>,
        todoPending: Int,
        level: Int,
    ): String {
        val levelName = when {
            level >= 10 -> "大罗金仙"
            level >= 9 -> "元婴真人"
            level >= 7 -> "金丹修士"
            level >= 4 -> "筑基修士"
            else -> "练气修士"
        }

        val timeGreeting = when (timePeriod) {
            TimePeriod.MORNING -> "早安"
            TimePeriod.FORENOON -> "上午好"
            TimePeriod.NOON -> "中午好"
            TimePeriod.AFTERNOON -> "下午好"
            TimePeriod.EVENING -> "晚上好"
            TimePeriod.LATE_NIGHT -> "夜深了，注意休息"
        }

        val contextHint = when {
            courses.isEmpty() && timePeriod == TimePeriod.MORNING ->
                "今天没有课，可以自由安排"
            courses.isEmpty() ->
                "今天没有课"
            timePeriod == TimePeriod.MORNING ->
                "今天有 ${courses.size} 门课，第一节是 ${courses.first().name}"
            timePeriod == TimePeriod.FORENOON || timePeriod == TimePeriod.AFTERNOON ->
                "今天有 ${courses.size} 门课"
            timePeriod == TimePeriod.EVENING && todoPending > 0 ->
                "还有 $todoPending 个待办未完成"
            timePeriod == TimePeriod.EVENING ->
                "今天辛苦了"
            timePeriod == TimePeriod.LATE_NIGHT ->
                "早点休息，明天继续加油"
            else -> null
        }

        return buildString {
            append(timeGreeting)
            append("，$levelName")
            if (contextHint != null) append("。$contextHint")
        }
    }

    // ── 数据类 ──

    private data class CourseSlot(
        val name: String,
        val startHour: Int,
        val startMinute: Int,
    )
}

enum class TimePeriod {
    MORNING,      // 06:00 - 09:00
    FORENOON,     // 09:00 - 12:00
    NOON,         // 12:00 - 14:00
    AFTERNOON,    // 14:00 - 18:00
    EVENING,      // 18:00 - 22:00
    LATE_NIGHT,   // 22:00 - 06:00
}
