package com.poxiao.app.zhijing.ui.classroom

internal enum class ClassFeedType(val label: String) {
    Task("任务"),
    Wrong("错题"),
    Note("笔记"),
    Streak("连续学习"),
}

internal data class ClassMember(
    val name: String,
    val minutes: Int,
    val completionPercent: Int,
    val isMe: Boolean = false,
)

internal data class ClassFeedEvent(
    val name: String,
    val action: String,
    val target: String,
    val course: String,
    val time: String,
    val likes: Int,
    val comments: Int,
    val type: ClassFeedType,
)

internal data class ClassTask(
    val id: Long = 0L,
    val classId: Long = 0L,
    val title: String,
    val dateRange: String,
    val progress: String,
    val status: String = "进行中",
    val initiator: String = "李明",
    val description: String = "坚持刷题，积累经验，一起进步！",
    val joinedCount: Int = 28,
    val totalCount: Int = 42,
    val overallDone: Int = 1412,
    val overallTotal: Int = 2500,
    val daysLeft: Int = 3,
    val myDone: Int = 32,
    val myTotal: Int = 50,
    val rules: List<String> = listOf(
        "本周内完成 50 道真题，题目来源为课程题库。",
        "统计个人完成数量，按完成情况获得班级积分。",
        "严禁抄袭，诚信参与，系统将自动记录答题数据。",
    ),
    val points: Int = 320,
    val joined: Boolean = true,
)

internal data class ClassCommunityData(
    val classId: Long = 0L,
    val name: String,
    val memberCount: Int,
    val announcement: String,
    val announcementDate: String,
    val goalPercent: Int,
    val goalDone: Int,
    val goalTotal: Int,
    val myRank: Int,
    val myMinutes: Int,
    val myCompletion: Int,
    val weeklyUp: Int,
    val members: List<ClassMember>,
    val allMembers: List<ClassMember> = members,
    val allMyRank: Int = myRank,
    val allMyMinutes: Int = myMinutes,
    val allMyCompletion: Int = myCompletion,
    val feed: List<ClassFeedEvent>,
    val task: ClassTask,
) {
    companion object {
        fun demo(): ClassCommunityData = ClassCommunityData(
            name = "2024 级数据结构 1 班",
            memberCount = 42,
            announcement = "本周开始进入第二章内容，请大家按时完成共学任务，一起加油！",
            announcementDate = "10月19日",
            goalPercent = 68,
            goalDone = 4,
            goalTotal = 6,
            myRank = 3,
            myMinutes = 240,
            myCompletion = 85,
            weeklyUp = 2,
            members = listOf(
                ClassMember("李明", 320, 100),
                ClassMember("王思雨", 280, 92),
                ClassMember("我", 240, 85, isMe = true),
                ClassMember("张子轩", 200, 78),
                ClassMember("陈佳怡", 180, 76),
                ClassMember("刘宇航", 150, 68),
                ClassMember("周雨彤", 120, 60),
                ClassMember("林浩", 110, 58),
                ClassMember("赵欣然", 98, 50),
                ClassMember("孙一凡", 80, 45),
                ClassMember("许嘉禾", 72, 42),
                ClassMember("何清和", 64, 40),
            ),
            feed = listOf(
                ClassFeedEvent("李明", "完成了作业", "第二章 · 线性表习题讨论", "《数据结构》", "2小时前", 12, 3, ClassFeedType.Task),
                ClassFeedEvent("王思雨", "整理了笔记", "树的遍历总结", "《数据结构》", "5小时前", 18, 5, ClassFeedType.Note),
                ClassFeedEvent("张子轩", "解决了一道错题", "二叉树的前序遍历", "《数据结构》", "昨天 20:30", 15, 4, ClassFeedType.Wrong),
                ClassFeedEvent("陈佳怡", "连续学习了 7 天，太棒了！", "连续学习 7 天", "坚持就是进步！", "昨天 18:12", 28, 6, ClassFeedType.Streak),
                ClassFeedEvent("刘宇航", "完成了视频课程", "第三章 · 栈和队列", "《数据结构》", "昨天 16:20", 9, 2, ClassFeedType.Task),
                ClassFeedEvent("赵雨菲", "整理了笔记", "图的存储结构笔记", "《数据结构》", "10月19日 21:03", 11, 1, ClassFeedType.Note),
            ),
            task = ClassTask(
                title = "本周完成 50 道真题",
                dateRange = "10月20日 - 10月26日",
                progress = "已完成 28 / 42 人",
            ),
        )
    }
}
