package com.poxiao.app.ui.gamification

data class Achievement(
    val id: String,
    val name: String,
    val description: String,
    val icon: String,
    val secret: Boolean = false,
)

object Achievements {

    val all = listOf(
        // 行为成就（可见）
        Achievement("first_task", "初入江湖", "完成第一个任务", "⚔️"),
        Achievement("ten_tasks", "勤勉修士", "累计完成 10 个任务", "📚"),
        Achievement("first_focus", "入定", "完成第一次番茄钟专注", "🧘"),
        Achievement("streak_7", "肝帝", "连续 7 天完成任务", "🔥"),

        // 隐藏成就
        Achievement("night_owl", "修仙真人", "凌晨还在修炼（0-5 点使用 App）", "🧙", secret = true),
        Achievement("early_bird", "闻鸡起舞", "早上 6 点前打开 App", "🦤", secret = true),
        Achievement("speed_demon", "闪电手", "创建任务后 1 分钟内完成", "⚡", secret = true),
        Achievement("all_quadrants", "四象限大师", "四个象限各完成过至少 1 个任务", "🎯", secret = true),
        Achievement("level_5", "金丹大成", "达到金丹期（Lv.3）", "💎", secret = true),
        Achievement("level_10", "大罗金仙", "达到满级", "🌟", secret = true),
        Achievement("food_adventurer", "美食探险家", "使用 5 次「今天吃啥」", "🍜", secret = true),
        Achievement("perfectionist", "完美主义者", "一次性完成任务（无顺延、无重复）", "✨", secret = true),
    )

    fun byId(id: String): Achievement? = all.find { it.id == id }
}
