package com.poxiao.app.zhijing.ui.classroom

internal data class TeacherTaskDraft(
    val title: String,
    val description: String,
    val taskType: String,
    val targetValue: Int,
    val targetUnit: String,
    val deadline: String,
    val points: Int,
)

internal enum class TeacherRisk(val label: String) {
    High("高风险"),
    Medium("中风险"),
    Low("低风险"),
}

internal enum class TeacherHandleStatus(val label: String) {
    Pending("待处理"),
    Reminded("已提醒"),
    Handled("已处理"),
    None("无需处理"),
}

internal data class TeacherStudent(
    val name: String,
    val numericId: Long = 0L,
    val studentId: String,
    val risk: TeacherRisk,
    val reason: String,
    val lastActive: String,
    val mastery: Int,
    val status: TeacherHandleStatus,
    val weekHours: Int = 5,
    val wrongCount: Int = 12,
    val completion: Int = 85,
    val weakPoints: List<Pair<String, Int>> = emptyList(),
    val activities: List<Triple<String, String, String>> = emptyList(),
    val trend: List<Float> = listOf(1f, 2.5f, 4f, 4.8f, 3.8f, 5f, 4.8f),
    val trend30: List<Float> = trend,
    val trend90: List<Float> = trend,
)

internal data class TeacherClassData(
    val classId: Long = 0L,
    val teacherName: String,
    val college: String,
    val className: String,
    val studentCount: Int,
    val activeToday: Int,
    val activeRate: Float,
    val mastery: Int,
    val warningCount: Int,
    val highRiskCount: Int = 5,
    val mediumRiskCount: Int = 8,
    val lowRiskCount: Int = 29,
    val trend: List<Float>,
    val trend30: List<Float> = trend,
    val trendLabels: List<String>,
    val recentSubmissions: List<Triple<String, String, String>>,
    val announcement: String,
    val announcementDate: String,
    val students: List<TeacherStudent>,
) {
    companion object {
        fun demo(): TeacherClassData {
            val names = listOf(
                "王小明", "李思雨", "张浩然", "陈美琪", "刘子轩", "赵欣怡", "周梓涵", "吴俊杰", "孙雨桐", "郑凯文",
                "林一诺", "何清和", "唐予星", "韩书宁", "沈亦舟", "顾南乔", "许嘉禾", "苏念安", "周雨桐", "林知远",
                "陈一诺", "吴思齐", "郑明哲", "王梓萱", "李昊然", "张雨欣", "刘泽宇", "陈子涵", "杨浩然", "黄诗涵",
                "赵子墨", "周欣妍", "吴雨泽", "徐嘉怡", "孙铭泽", "马思远", "朱雨桐", "胡一鸣", "郭思涵", "何雨轩",
                "高欣怡", "罗子涵",
            )
            val reasons = listOf(
                "连续 3 天未学习", "错题率上升", "任务逾期", "连续 3 天未学习", "错题率上升",
                "任务逾期", "错题率上升", "任务逾期", "连续 3 天未学习", "错题率上升",
            )
            val statuses = listOf(
                TeacherHandleStatus.Pending, TeacherHandleStatus.Pending, TeacherHandleStatus.Pending,
                TeacherHandleStatus.Pending, TeacherHandleStatus.Reminded, TeacherHandleStatus.Pending,
                TeacherHandleStatus.Handled, TeacherHandleStatus.Handled, TeacherHandleStatus.None, TeacherHandleStatus.None,
            )
            val highIndexes = setOf(0, 1, 2, 10, 11)
            val mediumIndexes = setOf(3, 4, 5, 12, 13, 14, 15, 16)
            val masteries = listOf(28, 35, 32, 58, 62, 55, 78, 81, 85, 90)
            val lastActives = listOf("3天前", "2天前", "3天前", "1天前", "2天前", "1天前", "今天", "2天前", "1天前", "今天")
            val students = names.mapIndexed { index, name ->
                val risk = when {
                    index in highIndexes -> TeacherRisk.High
                    index in mediumIndexes -> TeacherRisk.Medium
                    else -> TeacherRisk.Low
                }
                TeacherStudent(
                    name = name,
                    studentId = "20240123${45 + index}",
                    risk = risk,
                    reason = reasons.getOrNull(index) ?: reasons[index % reasons.size],
                    lastActive = lastActives[index % lastActives.size],
                    mastery = masteries.getOrNull(index) ?: (40 + (index * 7) % 55),
                    status = statuses.getOrNull(index) ?: listOf(
                        TeacherHandleStatus.Pending,
                        TeacherHandleStatus.Reminded,
                        TeacherHandleStatus.Handled,
                        TeacherHandleStatus.None,
                    )[index % 4],
                    weekHours = if (index == 0) 5 else 2 + (index * 3) % 6,
                    wrongCount = if (index == 0) 12 else 5 + (index * 5) % 18,
                    completion = if (index == 0) 85 else 38 + (index * 7) % 58,
                    weakPoints = listOf(
                        "树的遍历" to 42,
                        "图的应用" to 46,
                        "哈希表" to 52,
                        "动态规划" to 58,
                        "时间复杂度" to 60,
                    ),
                    activities = listOf(
                        Triple("完成了《链表实验报告》", "今天 09:31", "note"),
                        Triple("观看了《树的遍历》", "昨天 20:14", "video"),
                        Triple("提交了《图的应用分析》", "昨天 16:08", "task"),
                        Triple("完成了《期中复习题》", "10/18 19:22", "exam"),
                    ),
                    trend = listOf(1f, 2.5f, 4f, 4.8f, 3.8f, 5f, 4.8f),
                )
            }
            return TeacherClassData(
                teacherName = "李老师",
                college = "计算机与信息工程学院",
                className = "2024 级数据结构 1 班",
                studentCount = 42,
                activeToday = 31,
                activeRate = 73.8f,
                mastery = 68,
                warningCount = 5,
                trend = listOf(15f, 35f, 42f, 50f, 58f, 45f, 58f, 55f),
                trendLabels = listOf("10/14", "10/15", "10/16", "10/17", "10/18", "10/19", "10/20"),
                recentSubmissions = listOf(
                    Triple("王小明", "《数据结构习题1》", "10:28"),
                    Triple("李思雨", "《链表实验报告》", "09:41"),
                    Triple("张浩然", "《树的遍历作业》", "昨天"),
                    Triple("陈美琪", "《图的应用分析》", "昨天"),
                    Triple("刘子轩", "《期中复习题》", "10/18"),
                ),
                announcement = "关于期中考试安排的通知",
                announcementDate = "10月19日 16:20",
                students = students,
            )
        }
    }
}
