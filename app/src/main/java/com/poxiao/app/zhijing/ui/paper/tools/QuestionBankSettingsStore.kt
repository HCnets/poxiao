package com.poxiao.app.zhijing.ui.paper.tools

import android.content.Context

internal data class QuestionBankSettings(
    val defaultQuestionCount: Int = 20,
    val defaultDurationMinutes: Int = 90,
    val shuffleQuestions: Boolean = true,
    val autoSaveDraft: Boolean = true,
    val showAnswerAfterSubmit: Boolean = true,
    val showExplanation: Boolean = true,
    val manualGradingReminder: Boolean = true,
)

internal class QuestionBankSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("question_bank_settings", Context.MODE_PRIVATE)

    fun load(): QuestionBankSettings = QuestionBankSettings(
        defaultQuestionCount = prefs.getInt(KEY_COUNT, 20).takeIf { it in listOf(10, 20, 30) } ?: 20,
        defaultDurationMinutes = prefs.getInt(KEY_DURATION, 90).takeIf { it in listOf(60, 90, 120) } ?: 90,
        shuffleQuestions = prefs.getBoolean(KEY_SHUFFLE, true),
        autoSaveDraft = prefs.getBoolean(KEY_AUTO_SAVE, true),
        showAnswerAfterSubmit = prefs.getBoolean(KEY_SHOW_ANSWER, true),
        showExplanation = prefs.getBoolean(KEY_SHOW_EXPLANATION, true),
        manualGradingReminder = prefs.getBoolean(KEY_MANUAL_REMINDER, true),
    )

    fun save(settings: QuestionBankSettings) {
        prefs.edit()
            .putInt(KEY_COUNT, settings.defaultQuestionCount)
            .putInt(KEY_DURATION, settings.defaultDurationMinutes)
            .putBoolean(KEY_SHUFFLE, settings.shuffleQuestions)
            .putBoolean(KEY_AUTO_SAVE, settings.autoSaveDraft)
            .putBoolean(KEY_SHOW_ANSWER, settings.showAnswerAfterSubmit)
            .putBoolean(KEY_SHOW_EXPLANATION, settings.showExplanation)
            .putBoolean(KEY_MANUAL_REMINDER, settings.manualGradingReminder)
            .apply()
    }

    fun reset(): QuestionBankSettings {
        val defaults = QuestionBankSettings()
        save(defaults)
        return defaults
    }

    private companion object {
        const val KEY_COUNT = "default_question_count"
        const val KEY_DURATION = "default_duration_minutes"
        const val KEY_SHUFFLE = "shuffle_questions"
        const val KEY_AUTO_SAVE = "auto_save_draft"
        const val KEY_SHOW_ANSWER = "show_answer_after_submit"
        const val KEY_SHOW_EXPLANATION = "show_explanation"
        const val KEY_MANUAL_REMINDER = "manual_grading_reminder"
    }
}
