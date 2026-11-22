package com.poxiao.app.zhijing.domain.repo

import com.poxiao.app.zhijing.domain.model.AnswerRecord
import com.poxiao.app.zhijing.domain.model.AnswerStats
import com.poxiao.app.zhijing.domain.model.ExamPoint
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.Question
import java.time.LocalDate

/**
 * 知径仓储接口。
 *
 * 领域层只依赖这个接口；实现可以换 SharedPreferences（MVP）、Room（正式）、
 * 甚至未来的 KMP SQLDelight。所有方法都是 suspend，便于切 IO 线程。
 */
interface ZhijingRepository {

    // ---- 知识卡 ----
    suspend fun upsertCards(cards: List<KnowledgeCard>)
    suspend fun cardsForNote(noteId: String): List<KnowledgeCard>
    suspend fun allCards(): List<KnowledgeCard>
    suspend fun card(cardId: String): KnowledgeCard?
    suspend fun deleteCardsForNote(noteId: String)

    // ---- 题目 ----
    suspend fun upsertQuestions(questions: List<Question>)
    suspend fun questionsForCard(cardId: String): List<Question>
    suspend fun question(questionId: String): Question?

    // ---- 记忆状态 ----
    suspend fun memoryState(cardId: String): MemoryState?
    suspend fun upsertMemoryState(state: MemoryState)
    suspend fun memoryStates(): List<MemoryState>

    // ---- 作答 ----
    suspend fun saveAnswer(record: AnswerRecord)
    suspend fun answerStats(cardId: String): AnswerStats
    suspend fun recentAnswers(cardId: String, limit: Int = 20): List<AnswerRecord>

    // ---- 考试 ----
    suspend fun examTargets(): List<ExamTarget>
    suspend fun examTarget(id: String): ExamTarget?
    suspend fun upsertExamTarget(target: ExamTarget)
    suspend fun deleteExamTarget(id: String)
    suspend fun examPoints(targetId: String): List<ExamPoint>
    suspend fun upsertExamPoints(points: List<ExamPoint>)

    // ---- 计划 ----
    suspend fun replacePlan(dates: List<LocalDate>, items: List<PlanItem>)
    suspend fun planFor(date: LocalDate): List<PlanItem>
    suspend fun plansFrom(date: LocalDate): List<PlanItem>
    suspend fun updatePlanItem(item: PlanItem)
    suspend fun updatePlanDate(itemId: String, date: LocalDate)

    // ---- 维护 ----
    suspend fun clearAll()
    suspend fun exportJson(): String
    suspend fun importJson(json: String)
}
