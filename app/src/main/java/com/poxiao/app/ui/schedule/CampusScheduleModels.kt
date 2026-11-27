package com.poxiao.app.ui.schedule

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.poxiao.app.schedule.AcademicCourseBlock
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal data class CampusPeriod(
    val index: Int,
    val startMinute: Int,
    val endMinute: Int,
) {
    val startLabel: String get() = formatMinute(startMinute)
    val endLabel: String get() = formatMinute(endMinute)
    val rangeLabel: String get() = "$startLabel - $endLabel"
}

internal val CampusPeriods: List<CampusPeriod> = listOf(
    CampusPeriod(1, 8 * 60, 8 * 60 + 45),
    CampusPeriod(2, 8 * 60 + 55, 9 * 60 + 40),
    CampusPeriod(3, 10 * 60, 10 * 60 + 45),
    CampusPeriod(4, 10 * 60 + 55, 11 * 60 + 40),
    CampusPeriod(5, 14 * 60, 14 * 60 + 45),
    CampusPeriod(6, 14 * 60 + 55, 15 * 60 + 40),
    CampusPeriod(7, 16 * 60, 16 * 60 + 45),
    CampusPeriod(8, 16 * 60 + 55, 17 * 60 + 40),
    CampusPeriod(9, 19 * 60, 19 * 60 + 45),
    CampusPeriod(10, 19 * 60 + 55, 20 * 60 + 40),
    CampusPeriod(11, 20 * 60 + 50, 21 * 60 + 35),
    CampusPeriod(12, 21 * 60 + 45, 22 * 60 + 30),
)

internal val CampusCourseColors: List<Long> = listOf(
    0xFF3B7DF8,
    0xFF4FAE74,
    0xFFF08A4B,
    0xFFE05A5A,
    0xFF8B6FD6,
    0xFF39B8A8,
    0xFFE0B13F,
    0xFF8B98AD,
)

/** 手工添加的课程，独立于教务缓存；存 SharedPreferences，不上传。 */
internal data class CampusLocalCourse(
    val id: String = "local-${UUID.randomUUID()}",
    val courseName: String,
    val teacher: String,
    val room: String,
    val dayOfWeek: Int,
    val period: Int,
    val weekMode: String = "全部周次",
    val colorArgb: Long = CampusCourseColors.first(),
    val reminderMinutes: Int = 10,
    val note: String = "",
)

internal data class CampusCourse(
    val id: String,
    val courseName: String,
    val teacher: String,
    val room: String,
    val dayOfWeek: Int,
    val majorIndex: Int,
    val startMinute: Int,
    val endMinute: Int,
    val timeRange: String,
    val accent: Color,
    val required: Boolean = true,
    val reminderMinutes: Int = 10,
    val note: String = "",
    val local: Boolean = false,
)

internal fun AcademicCourseBlock.toCampusCourse(table: PeriodTable): CampusCourse {
    val slot = table.slot(majorIndex) ?: PeriodTable.Default.slot(majorIndex)
    val start = slot?.startMinute ?: (8 * 60)
    val end = slot?.endMinute ?: (start + 90)
    return CampusCourse(
        id = "academic-$dayOfWeek-$majorIndex-$courseName",
        courseName = courseName,
        teacher = teacher,
        room = classroom,
        dayOfWeek = dayOfWeek,
        majorIndex = majorIndex,
        startMinute = start,
        endMinute = end,
        timeRange = slot?.let { "${formatMinute(it.startMinute)} - ${formatMinute(it.endMinute)}" }
            ?: "${formatMinute(start)} - ${formatMinute(end)}",
        accent = Color(accent),
        required = true,
    )
}

internal fun CampusLocalCourse.toCampusCourse(table: PeriodTable = PeriodTable.Default): CampusCourse {
    val period = CampusPeriods.firstOrNull { it.index == this.period } ?: CampusPeriods.first()
    val major = table.all.minByOrNull { kotlin.math.abs(it.startMinute - period.startMinute) }?.majorIndex ?: 1
    return CampusCourse(
        id = id,
        courseName = courseName,
        teacher = teacher,
        room = room,
        dayOfWeek = dayOfWeek,
        majorIndex = major,
        startMinute = period.startMinute,
        endMinute = period.endMinute,
        timeRange = period.rangeLabel,
        accent = Color(colorArgb),
        reminderMinutes = reminderMinutes,
        note = note,
        local = true,
    )
}

internal fun formatMinute(minute: Int): String =
    "%02d:%02d".format(minute.coerceIn(0, 24 * 60) / 60, minute.coerceIn(0, 24 * 60) % 60)

internal object CampusScheduleStore {
    private const val PREFS = "campus_schedule"
    private const val KEY = "local_courses"

    fun load(context: Context): List<CampusLocalCourse> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        CampusLocalCourse(
                            id = obj.optString("id").ifBlank { "local-${UUID.randomUUID()}" },
                            courseName = obj.optString("courseName"),
                            teacher = obj.optString("teacher"),
                            room = obj.optString("room"),
                            dayOfWeek = obj.optInt("dayOfWeek", 1).coerceIn(1, 7),
                            period = obj.optInt("period", 1).coerceIn(1, 12),
                            weekMode = obj.optString("weekMode", "全部周次"),
                            colorArgb = obj.optLong("colorArgb", CampusCourseColors.first()),
                            reminderMinutes = obj.optInt("reminderMinutes", 10),
                            note = obj.optString("note"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, courses: List<CampusLocalCourse>) {
        val array = JSONArray()
        courses.forEach { course ->
            array.put(
                JSONObject().apply {
                    put("id", course.id)
                    put("courseName", course.courseName)
                    put("teacher", course.teacher)
                    put("room", course.room)
                    put("dayOfWeek", course.dayOfWeek)
                    put("period", course.period)
                    put("weekMode", course.weekMode)
                    put("colorArgb", course.colorArgb)
                    put("reminderMinutes", course.reminderMinutes)
                    put("note", course.note)
                },
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, array.toString())
            .apply()
    }
}
