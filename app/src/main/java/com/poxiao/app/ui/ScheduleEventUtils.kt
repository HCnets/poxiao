package com.poxiao.app.ui

/**
 * 考试/作业压力事件统一判断逻辑。
 *
 * 同时检查 event.type 和 event.title/note：
 * - type 匹配：考试、作业、复习
 * - title/note 关键词：考试、考、测验、小测、期中、期末、作业、DDL、截止、复习
 */
internal fun ScheduleExtraEvent.isAcademicPressureEvent(): Boolean {
    val trimmed = type.trim()
    if (trimmed in setOf("考试", "作业", "复习")) return true

    val combined = "$title $note"
    val keywords = setOf("考试", "考", "测验", "小测", "期中", "期末",
        "作业", "ddl", "截止", "复习")
    return keywords.any { combined.contains(it, ignoreCase = true) }
}

/**
 * 判断用户输入是否包含考试/学业压力语义。
 */
internal fun isExamRelatedPrompt(prompt: String): Boolean {
    val lower = prompt.lowercase()
    val keywords = setOf("今天.*考|明天.*考|考试|考.*高数|期末|期中|小测|测验|考.*试")
    return keywords.any { pattern ->
        Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(lower)
    }
}
