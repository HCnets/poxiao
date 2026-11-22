package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.domain.model.AnswerRecord
import com.poxiao.app.zhijing.domain.model.AnswerStats
import com.poxiao.app.zhijing.domain.model.ExamPoint
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.repo.ZhijingRepository
import java.time.LocalDate

/**
 * 插件适配器测试使用的内存仓储。
 *
 * 与既有 ZhijingServiceTest.FakeRepo 行为一致，但放在测试可见的顶层，
 * 供多个插件测试共享；不修改生产代码。
 */
class FakeZhijingRepository : ZhijingRepository {

    val cards = linkedMapOf<String, KnowledgeCard>()
    val questions = linkedMapOf<String, Question>()
    val states = linkedMapOf<String, MemoryState>()
    val answers = mutableListOf<AnswerRecord>()
    val targets = linkedMapOf<String, ExamTarget>()
    val points = mutableListOf<ExamPoint>()
    val plan = mutableListOf<PlanItem>()

    var exportedJson: String = "{}"
    var importedJson: String? = null

    override suspend fun upsertCards(cards: List<KnowledgeCard>) {
        cards.forEach { this.cards[it.id] = it }
    }

    override suspend fun cardsForNote(noteId: String): List<KnowledgeCard> =
        cards.values.filter { it.noteId == noteId }

    override suspend fun allCards(): List<KnowledgeCard> = cards.values.toList()

    override suspend fun card(cardId: String): KnowledgeCard? = cards[cardId]

    override suspend fun deleteCardsForNote(noteId: String) {
        val ids = cards.values.filter { it.noteId == noteId }.map { it.id }.toSet()
        ids.forEach {
            cards.remove(it)
            states.remove(it)
        }
        questions.entries.removeAll { it.value.cardId in ids }
    }

    override suspend fun upsertQuestions(questions: List<Question>) {
        questions.forEach { this.questions[it.id] = it }
    }

    override suspend fun questionsForCard(cardId: String): List<Question> =
        questions.values.filter { it.cardId == cardId }

    override suspend fun question(questionId: String): Question? = questions[questionId]

    override suspend fun memoryState(cardId: String): MemoryState? = states[cardId]

    override suspend fun upsertMemoryState(state: MemoryState) {
        states[state.cardId] = state
    }

    override suspend fun memoryStates(): List<MemoryState> = states.values.toList()

    override suspend fun saveAnswer(record: AnswerRecord) {
        answers += record
    }

    override suspend fun answerStats(cardId: String): AnswerStats {
        val list = answers.filter { it.cardId == cardId }
        return AnswerStats(
            cardId = cardId,
            total = list.size,
            correct = list.count { it.correct },
            avgLatencyMs = if (list.isEmpty()) 0 else list.map { it.latencyMs }.average().toLong(),
            lastAnsweredAt = list.maxOfOrNull { it.answeredAt },
        )
    }

    override suspend fun recentAnswers(cardId: String, limit: Int): List<AnswerRecord> =
        answers.filter { it.cardId == cardId }.sortedByDescending { it.answeredAt }.take(limit)

    override suspend fun examTargets(): List<ExamTarget> = targets.values.toList()

    override suspend fun examTarget(id: String): ExamTarget? = targets[id]

    override suspend fun upsertExamTarget(target: ExamTarget) {
        targets[target.id] = target
    }

    override suspend fun deleteExamTarget(id: String) {
        targets.remove(id)
        points.removeAll { it.examTargetId == id }
    }

    override suspend fun examPoints(targetId: String): List<ExamPoint> =
        points.filter { it.examTargetId == targetId }

    override suspend fun upsertExamPoints(points: List<ExamPoint>) {
        this.points += points
    }

    override suspend fun replacePlan(dates: List<LocalDate>, items: List<PlanItem>) {
        plan.removeAll { it.planDate in dates }
        plan += items
    }

    override suspend fun planFor(date: LocalDate): List<PlanItem> =
        plan.filter { it.planDate == date }

    override suspend fun plansFrom(date: LocalDate): List<PlanItem> =
        plan.filter { it.planDate >= date }

    override suspend fun updatePlanItem(item: PlanItem) {
        val index = plan.indexOfFirst { it.id == item.id }
        if (index >= 0) plan[index] = item
    }

    override suspend fun updatePlanDate(itemId: String, date: LocalDate) {
        val index = plan.indexOfFirst { it.id == itemId }
        if (index >= 0) plan[index] = plan[index].copy(planDate = date)
    }

    override suspend fun clearAll() {
        cards.clear()
        questions.clear()
        states.clear()
        answers.clear()
        targets.clear()
        points.clear()
        plan.clear()
    }

    override suspend fun exportJson(): String = exportedJson

    override suspend fun importJson(json: String) {
        importedJson = json
    }
}
