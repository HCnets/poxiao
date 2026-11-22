package com.poxiao.app.zhijing.ui.classroom

import com.poxiao.app.classroom.WeeklyDailyPoint
import com.poxiao.app.classroom.WeeklyReport
import com.poxiao.app.classroom.WeeklyStudentRow

/**
 * 教师周报的只读演示数据。
 *
 * 仅在后端不可达或尚未选择班级时展示，并在界面上明确标注“只读演示”。
 * 数据全部为虚构，不含邮箱或真实身份。
 */
internal object ClassroomDemoData {

    val weeklyReport: WeeklyReport = WeeklyReport(
        classId = 0,
        className = "高一(3)班 · 算法与思维（演示）",
        weekStart = "2026-11-16",
        weekEnd = "2026-11-22",
        totalStudents = 12,
        activeStudents = 10,
        totalMinutes = 742,
        avgMinutesPerActiveStudent = 74.2,
        cardsReviewed = 960,
        correctCount = 792,
        reviewAccuracy = 0.825,
        daily = listOf(
            WeeklyDailyPoint("2026-11-16", 96, 8),
            WeeklyDailyPoint("2026-11-17", 118, 9),
            WeeklyDailyPoint("2026-11-18", 132, 10),
            WeeklyDailyPoint("2026-11-19", 104, 8),
            WeeklyDailyPoint("2026-11-20", 146, 10),
            WeeklyDailyPoint("2026-11-21", 88, 7),
            WeeklyDailyPoint("2026-11-22", 58, 5),
        ),
        students = listOf(
            WeeklyStudentRow("陈一诺", 102, 120, 101, 0.8417, 5),
            WeeklyStudentRow("林知远", 88, 110, 92, 0.8364, 4),
            WeeklyStudentRow("周雨桐", 76, 98, 80, 0.8163, 4),
            WeeklyStudentRow("吴思齐", 72, 92, 74, 0.8043, 3),
            WeeklyStudentRow("许嘉禾", 68, 84, 70, 0.8333, 4),
            WeeklyStudentRow("郑明哲", 66, 82, 68, 0.8293, 3),
            WeeklyStudentRow("苏念安", 62, 78, 63, 0.8077, 3),
            WeeklyStudentRow("何清和", 58, 72, 58, 0.8056, 3),
            WeeklyStudentRow("唐予星", 54, 68, 55, 0.8088, 2),
            WeeklyStudentRow("韩书宁", 48, 60, 48, 0.8000, 2),
            WeeklyStudentRow("沈亦舟", 26, 50, 40, 0.8000, 1),
            WeeklyStudentRow("顾南乔", 22, 46, 43, 0.9348, 1),
        ),
        suppressed = false,
        reason = null,
    )
}
