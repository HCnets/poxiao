package com.poxiao.app.zhijing.domain.service

import com.poxiao.app.zhijing.domain.algo.DailyPlanComposer
import com.poxiao.app.zhijing.domain.algo.ExamCountdownPlanner
import com.poxiao.app.zhijing.domain.algo.ExamPlanner
import com.poxiao.app.zhijing.domain.algo.Fsrs6Scheduler
import com.poxiao.app.zhijing.domain.algo.FsrsScheduler
import com.poxiao.app.zhijing.domain.algo.KnowledgeCardExtractor
import com.poxiao.app.zhijing.domain.algo.MasteryEstimator
import com.poxiao.app.zhijing.domain.algo.QuestionFactory
import com.poxiao.app.zhijing.domain.model.AnswerRecord
import com.poxiao.app.zhijing.domain.model.CardEvidence
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamCoverage
import com.poxiao.app.zhijing.domain.model.ExamPoint
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.InMemoryReviewLogStore
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.ReviewLog
import com.poxiao.app.zhijing.domain.model.ReviewLogStore
import com.poxiao.app.zhijing.domain.model.ZhijingConfig
import com.poxiao.app.zhijing.domain.repo.ZhijingRepository
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

/**
 * 知径应用服务：把领域算法、仓储、UI 串起来。
 *
 * 这一层不依赖 Android，UI 通过它完成"生成卡 → 出题 → 建路径 → 答题 → 出证据"。
 * 所有公开方法返回 [Result]，失败时给出可读原因，UI 负责展示空态/错误态。
 */
class ZhijingService(
    private val repo: ZhijingRepository,
    private val extractor: KnowledgeCardExtractor = KnowledgeCardExtractor(),
    private val questionFactory: QuestionFactory = QuestionFactory(),
    private val scheduler: FsrsScheduler = FsrsScheduler(),
    private val planner: ExamCountdownPlanner = ExamCountdownPlanner(),
    private val masteryEstimator: MasteryEstimator = MasteryEstimator(),
    private val config: ZhijingConfig = ZhijingConfig(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    /** FSRS-6 是 V2 作答的默认调度器；旧版 scheduler 保留给既有 UI 调用。 */
    private val fsrs6: Fsrs6Scheduler = Fsrs6Scheduler(),
    private val examPlanner: ExamPlanner = ExamPlanner(),
    private val planComposer: DailyPlanComposer = DailyPlanComposer(),
    /**
     * 复习日志端口。生产环境请注入 RoomReviewLogStore(db.reviewLogDao())；
     * 默认用进程内实现，保证未接线时 submitAnswerV2 仍可工作。
     */
    private val reviewLogStore: ReviewLogStore = InMemoryReviewLogStore(),
) {

    data class PathResult(
        val target: ExamTarget,
        val plans: List<DailyPlan>,
        val totalItems: Int,
        val overloadedDays: List<LocalDate>,
    )

    data class SubmitResult(
        val state: MemoryState,
        val masteryDisplay: Double,
        val correct: Boolean,
        val nextDueAt: Long,
        val feedback: String,
    )

    /** V2 作答结果：额外带回本次追加的 ReviewLog，便于 UI/测试核对。 */
    data class SubmitV2Result(
        val state: MemoryState,
        val log: ReviewLog,
        val masteryDisplay: Double,
        val correct: Boolean,
        val nextDueAt: Long,
        val feedback: String,
    )

    data class EvidenceResult(
        val target: ExamTarget,
        val cards: List<CardEvidence>,
        val coverage: ExamCoverage,
        val averageMastery: Double,
        val todayDone: Int,
        val todayTotal: Int,
        val streakDays: Int,
    )

    /** 从一条笔记生成知识卡与题目；[replaceExisting] 为 true 时先清掉该笔记的旧卡。 */
    suspend fun generateFromNote(
        note: KnowledgeCardExtractor.NoteInput,
        replaceExisting: Boolean = true,
    ): Result<List<KnowledgeCard>> = runCatching {
        val now = clock()
        val cards = extractor.extract(note, now)
        if (cards.isEmpty()) {
            throw IllegalStateException("这条笔记还没有可抽取的知识点。补一段定义、定理或结论再试。")
        }
        if (replaceExisting) {
            repo.deleteCardsForNote(note.noteId)
        }
        repo.upsertCards(cards)
        val questions = questionFactory.generateFor(cards, now)
        repo.upsertQuestions(questions.values.flatten())
        cards
    }

    /** 创建考试目标；同课程同日期视为同一个目标，返回已有 id。 */
    suspend fun createExamTarget(
        title: String,
        courseName: String,
        examDate: LocalDate,
        dailyMinutes: Int = 20,
        sourceEventId: String? = null,
    ): Result<ExamTarget> = runCatching {
        val existing = repo.examTargets().firstOrNull {
            it.courseName == courseName && it.examDate == examDate
        }
        if (existing != null) return@runCatching existing
        val target = ExamTarget(
            id = "exam_" + (title + courseName + examDate).hashCode().toUInt().toString(16),
            title = title,
            courseName = courseName,
            examDate = examDate,
            dailyMinutes = dailyMinutes.coerceIn(5, 240),
            sourceEventId = sourceEventId,
            createdAt = clock(),
        )
        repo.upsertExamTarget(target)
        target
    }

    /** 生成从今天到考前的完整路径，并落库。 */
    suspend fun buildPath(
        targetId: String,
        today: LocalDate = LocalDate.now(),
    ): Result<PathResult> = runCatching {
        val target = repo.examTarget(targetId)
            ?: throw IllegalStateException("考试目标不存在，可能已被删除。")
        val allCards = repo.allCards()
        val courseCards = allCards.filter { it.courseName == target.courseName }
        val cards = if (courseCards.isNotEmpty()) courseCards else allCards
        if (cards.isEmpty()) {
            return@runCatching PathResult(target, emptyList(), 0, emptyList())
        }

        val states = repo.memoryStates().associateBy { it.cardId }
        val points = repo.examPoints(targetId)
        val weightByCard = points
            .filter { it.cardId != null }
            .groupBy { it.cardId!! }
            .mapValues { (_, list) -> list.sumOf { it.weight }.coerceIn(1.0, 3.0) }

        val plannerCards = cards.map { card ->
            val recent = runCatching { repo.recentAnswers(card.id, 1).firstOrNull() }.getOrNull()
            ExamCountdownPlanner.PlannerCard(
                card = card,
                state = states[card.id],
                examWeight = weightByCard[card.id] ?: 1.0,
                lastGrade = recent?.grade,
                hasQuestions = true,
            )
        }

        val result = planner.plan(today, target, plannerCards, clock())
        repo.replacePlan(result.plans.map { it.date }, result.plans.flatMap { it.items })
        PathResult(target, result.plans, result.totalItems, result.overloadedDays)
    }

    /**
     * 读取已落库的 7 天路径；没有数据时才重建。
     *
     * 与 [buildPath] 的区别：不调用 replacePlan，不会把已完成的计划项重置为 PENDING。
     * 日课页每次进入都走这里；只有用户主动“重排”才重建。
     */
    suspend fun loadPath(
        targetId: String,
        today: LocalDate = LocalDate.now(),
    ): Result<PathResult> = runCatching {
        val target = repo.examTarget(targetId)
            ?: throw IllegalStateException("考试目标不存在，可能已被删除。")
        val dates = buildList {
            var cursor = today
            while (cursor < target.examDate) {
                add(cursor)
                cursor = cursor.plusDays(1)
            }
            if (isEmpty()) add(today)
        }
        val items = repo.plansFrom(today).filter { it.planDate in dates }
        if (items.isEmpty()) {
            return@runCatching buildPath(targetId, today).getOrThrow()
        }
        val byDate = items.groupBy { it.planDate }
        val plans = dates.map { date ->
            val dayItems = byDate[date].orEmpty()
                .sortedWith(compareByDescending<PlanItem> { it.priority }.thenBy { it.id })
            val minutes = dayItems.sumOf { it.minutes }
            DailyPlan(
                date = date,
                items = dayItems,
                totalMinutes = minutes,
                overloaded = minutes > target.dailyMinutes * 1.5,
                summary = "今日 ${dayItems.size} 项 · 约 $minutes 分钟",
            )
        }
        val overloadedDays = plans.filter { it.overloaded }.map { it.date }
        PathResult(
            target = target,
            plans = plans,
            totalItems = plans.sumOf { it.items.size },
            overloadedDays = overloadedDays,
        )
    }

    /** 今日队列：优先读已落库的计划；没有就现场生成。 */
    suspend fun todayPlan(
        targetId: String,
        today: LocalDate = LocalDate.now(),    ): Result<DailyPlan> = runCatching {
        val existing = repo.planFor(today)
        if (existing.isNotEmpty()) {
            val target = repo.examTarget(targetId)
            return@runCatching DailyPlan(
                date = today,
                items = existing.sortedBy { it.priority * -1 },
                totalMinutes = existing.sumOf { it.minutes },
                overloaded = target != null && existing.sumOf { it.minutes } > target.dailyMinutes * 1.5,
                summary = if (target != null) {
                    "今日 ${existing.size} 项 · 约 ${existing.sumOf { it.minutes }} 分钟"
                } else {
                    "今日 ${existing.size} 项"
                },
            )
        }
        buildPath(targetId, today).getOrThrow().plans.firstOrNull()
            ?: DailyPlan(today, emptyList(), 0, false, "今天没有安排。")
    }

    /** 取一组待答题：优先今日计划，其次到期卡，最后随机新卡。 */
    suspend fun questionsForToday(
        targetId: String,
        today: LocalDate = LocalDate.now(),
        limit: Int = 20,
    ): Result<List<Question>> = runCatching {
        val plan = todayPlan(targetId, today).getOrThrow()
        val cardIds = plan.items.map { it.cardId }.distinct()
        val fromPlan = cardIds.flatMap { repo.questionsForCard(it) }
        if (fromPlan.isNotEmpty()) return@runCatching fromPlan.take(limit)

        val due = repo.memoryStates().filter { it.isDue(clock()) }
            .sortedBy { it.dueAt }
            .mapNotNull { repo.card(it.cardId) }
        val dueQuestions = due.flatMap { repo.questionsForCard(it.id) }
        if (dueQuestions.isNotEmpty()) return@runCatching dueQuestions.take(limit)

        val all = repo.allCards()
        all.flatMap { repo.questionsForCard(it.id) }.take(limit)
    }

    /** 提交一次作答：更新 FSRS、掌握度、作答记录，并把计划项标记完成。 */
    suspend fun submitAnswer(
        questionId: String,
        grade: ReviewGrade,
        latencyMs: Long,
        now: Long = clock(),
        today: LocalDate = LocalDate.now(),
    ): Result<SubmitResult> = runCatching {
        val question = repo.question(questionId)
            ?: throw IllegalStateException("题目不存在，可能已被删除。")
        val card = repo.card(question.cardId)
            ?: throw IllegalStateException("知识卡不存在，可能已被删除。")
        val state = repo.memoryState(card.id)
        val expected = masteryEstimator.expectedLatencyMs(question.difficulty, question.stem.length)
        val correct = grade != ReviewGrade.AGAIN

        val newState = if (state == null) {
            val m = masteryEstimator.initial(grade)
            scheduler.initialState(card.id, grade, now, config, m)
        } else {
            val m = masteryEstimator.update(state.mastery, grade, latencyMs, expected)
            scheduler.review(state, grade, now, config, m)
        }

        repo.upsertMemoryState(newState)
        repo.saveAnswer(
            AnswerRecord(
                id = "ans_${question.id}_$now",
                questionId = question.id,
                cardId = card.id,
                grade = grade,
                correct = correct,
                latencyMs = latencyMs.coerceAtLeast(0),
                answeredAt = now,
            ),
        )

        val plan = repo.planFor(today)
        plan.firstOrNull { it.cardId == card.id && it.status == PlanItemStatus.PENDING }
            ?.let { repo.updatePlanItem(it.copy(status = PlanItemStatus.DONE)) }

        val stats = repo.answerStats(card.id)
        val display = masteryEstimator.display(newState.mastery, stats)
        SubmitResult(
            state = newState,
            masteryDisplay = display,
            correct = correct,
            nextDueAt = newState.dueAt,
            feedback = feedbackOf(grade, display),
        )
    }

    /**
     * V2 作答：FSRS-6 + 只追加 ReviewLog。
     *
     * 写入顺序：
     * 1. 计算新 MemoryState；
     * 2. 先追加 ReviewLog（事实源）；
     * 3. 再 upsert MemoryState；
     * 4. 保存 AnswerRecord、标记计划完成。
     *
     * 若第 3 步失败，日志仍在，可用 [ReviewLogReplayer] 恢复；反过来则不会出现
     * "状态变了但没有日志"的黑账。
     */
    suspend fun submitAnswerV2(
        questionId: String,
        grade: ReviewGrade,
        latencyMs: Long,
        now: Long = clock(),
        today: LocalDate = LocalDate.now(),
    ): Result<SubmitV2Result> = runCatching {
        val question = repo.question(questionId)
            ?: throw IllegalStateException("题目不存在，可能已被删除。")
        val card = repo.card(question.cardId)
            ?: throw IllegalStateException("知识卡不存在，可能已被删除。")
        val previous = repo.memoryState(card.id)
        val expected = masteryEstimator.expectedLatencyMs(question.difficulty, question.stem.length)
        val correct = grade != ReviewGrade.AGAIN

        val mastery = if (previous == null) {
            masteryEstimator.initial(grade)
        } else {
            masteryEstimator.update(previous.mastery, grade, latencyMs, expected)
        }

        val outcome = if (previous == null) {
            fsrs6.initialReview(card.id, grade, now, mastery)
        } else {
            fsrs6.reviewDetailed(previous, grade, now, mastery)
        }

        val log = ReviewLog(
            id = UUID.randomUUID().toString(),
            cardId = card.id,
            rating = grade.value,
            stateBefore = outcome.phaseBefore,
            stabilityBefore = outcome.stabilityBefore,
            difficultyBefore = outcome.difficultyBefore,
            elapsedDays = outcome.elapsedDays,
            scheduledDays = outcome.scheduledDays,
            stateAfter = outcome.phaseAfter,
            stabilityAfter = outcome.state.stability,
            difficultyAfter = outcome.state.difficulty,
            schedulerVersion = Fsrs6Scheduler.VERSION,
            reviewedAt = now,
            latencyMs = latencyMs.coerceAtLeast(0),
            sameDay = outcome.sameDay,
        )

        reviewLogStore.append(log)
        repo.upsertMemoryState(outcome.state)
        repo.saveAnswer(
            AnswerRecord(
                id = "ans_${question.id}_$now",
                questionId = question.id,
                cardId = card.id,
                grade = grade,
                correct = correct,
                latencyMs = latencyMs.coerceAtLeast(0),
                answeredAt = now,
                schedulerVersion = Fsrs6Scheduler.VERSION,
            ),
        )

        val plan = repo.planFor(today)
        plan.firstOrNull { it.cardId == card.id && it.status == PlanItemStatus.PENDING }
            ?.let { repo.updatePlanItem(it.copy(status = PlanItemStatus.DONE)) }

        val stats = repo.answerStats(card.id)
        val display = masteryEstimator.display(outcome.state.mastery, stats)
        SubmitV2Result(
            state = outcome.state,
            log = log,
            masteryDisplay = display,
            correct = correct,
            nextDueAt = outcome.state.dueAt,
            feedback = feedbackOf(grade, display),
        )
    }

    /**
     * 考试规划：预测每张卡在考试日的 R_i(T)，给出优先级、动作与理由。
     * 不写库，纯计算；冲刺保持率由 [ExamModePolicy] 内部决定。
     */
    suspend fun examPlan(
        targetId: String,
        now: Long = clock(),
        dailyMinutes: Int? = null,
        coverageThreshold: Double = 0.90,
    ): Result<ExamPlanner.Plan> = runCatching {
        val target = repo.examTarget(targetId)
            ?: throw IllegalStateException("考试目标不存在，可能已被删除。")
        val cards = cardsForTarget(target)
        val states = repo.memoryStates().associateBy { it.cardId }
        val weights = weightsByCard(repo.examPoints(targetId))
        val inputs = cards.map { card ->
            ExamPlanner.CardInput(
                card = card,
                state = states[card.id],
                weight = weights[card.id] ?: 1.0,
            )
        }
        examPlanner.plan(
            examDate = target.examDate,
            cards = inputs,
            now = now,
            dailyMinutes = (dailyMinutes ?: target.dailyMinutes).coerceIn(5, 240),
            coverageThreshold = coverageThreshold,
        )
    }

    /**
     * 今日计划 V2：FSRS-6 合成 60 分钟基线 / 5 分钟最低版。
     *
     * [persist] 为 true 时用新计划替换当天的旧计划项；默认 false，
     * 方便 UI 先预览再决定是否落库，也不会误删倒排规划器生成的当天计划。
     */
    suspend fun todayPlanV2(
        targetId: String,
        today: LocalDate = LocalDate.now(),
        now: Long = clock(),
        availableMinutes: Int? = null,
        minimumMode: Boolean = false,
        persist: Boolean = false,
    ): Result<DailyPlan> = runCatching {
        val target = repo.examTarget(targetId)
            ?: throw IllegalStateException("考试目标不存在，可能已被删除。")
        val cards = cardsForTarget(target)
        val states = repo.memoryStates().associateBy { it.cardId }
        val weights = weightsByCard(repo.examPoints(targetId))
        val inputs = cards.map { card ->
            DailyPlanComposer.CardInput(
                card = card,
                state = states[card.id],
                weight = weights[card.id] ?: 1.0,
                hasQuestions = true,
            )
        }
        val plan = planComposer.compose(
            today = today,
            target = target,
            cards = inputs,
            now = now,
            availableMinutes = availableMinutes,
            minimumMode = minimumMode,
        )
        if (persist) {
            repo.replacePlan(listOf(today), plan.items)
        }
        plan
    }

    /** 与 buildPath 相同的取卡规则：优先本课程卡；本课程没有卡时退回全部卡。 */
    private suspend fun cardsForTarget(target: ExamTarget): List<KnowledgeCard> {
        val all = repo.allCards()
        val courseCards = all.filter { it.courseName == target.courseName }
        return if (courseCards.isNotEmpty()) courseCards else all
    }

    /** 真题权重：同一张卡多个考点求和，限制在 1.0..3.0，避免单卡权重失控。 */
    private fun weightsByCard(points: List<ExamPoint>): Map<String, Double> = points
        .filter { it.cardId != null }
        .groupBy { it.cardId!! }
        .mapValues { (_, list) -> list.sumOf { it.weight }.coerceIn(1.0, 3.0) }

    /** 证据页：掌握度、真题覆盖、今日完成度、连续天数。 */
    suspend fun evidence(
        targetId: String,
        today: LocalDate = LocalDate.now(),
    ): Result<EvidenceResult> = runCatching {
        val target = repo.examTarget(targetId)
            ?: throw IllegalStateException("考试目标不存在。")
        val allCards = repo.allCards()
        val courseCards = allCards.filter { it.courseName == target.courseName }
        val cards = if (courseCards.isNotEmpty()) courseCards else allCards
        val states = repo.memoryStates().associateBy { it.cardId }
        val points = repo.examPoints(targetId)

        val evidence = cards.map { card ->
            val state = states[card.id]
            val stats = repo.answerStats(card.id)
            CardEvidence(
                cardId = card.id,
                title = card.title,
                mastery = if (state == null) 0.0 else masteryEstimator.display(state.mastery, stats),
                reps = state?.reps ?: 0,
                lapses = state?.lapses ?: 0,
                nextDueAt = state?.dueAt,
            )
        }

        val mastered = evidence.filter { it.mastery >= config.masteryThreshold }.map { it.cardId }.toSet()
        val mapped = points.filter { it.cardId != null }
        val covered = mapped.count { it.cardId in mastered }
        val coverage = ExamCoverage(
            examTargetId = targetId,
            totalPoints = mapped.size,
            coveredPoints = covered,
            coverage = if (mapped.isEmpty()) 0.0 else covered.toDouble() / mapped.size,
            weakPoints = mapped.filter { it.cardId !in mastered }.take(10),
        )

        val plan = repo.planFor(today)
        val streak = computeStreak(repo.plansFrom(today.minusDays(30)), today)
        EvidenceResult(
            target = target,
            cards = evidence.sortedBy { it.mastery },
            coverage = coverage,
            averageMastery = if (evidence.isEmpty()) 0.0 else evidence.map { it.mastery }.average(),
            todayDone = plan.count { it.status == PlanItemStatus.DONE },
            todayTotal = plan.size,
            streakDays = streak,
        )
    }

    suspend fun markPlanItem(itemId: String, status: PlanItemStatus): Result<Unit> = runCatching {
        val items = repo.plansFrom(LocalDate.now().minusDays(60))
        items.firstOrNull { it.id == itemId }?.let { repo.updatePlanItem(it.copy(status = status)) }
    }

    suspend fun listExamTargets(): Result<List<ExamTarget>> = runCatching { repo.examTargets() }

    suspend fun listCards(): Result<List<KnowledgeCard>> = runCatching { repo.allCards() }

    /** 答题前读取当前卡的展示掌握度，用于“掌握度变化”前后对比。 */
    suspend fun cardMastery(cardId: String): Double? = runCatching {
        val state = repo.memoryState(cardId) ?: return@runCatching null
        val stats = repo.answerStats(cardId)
        masteryEstimator.display(state.mastery, stats)
    }.getOrNull()

    /** 把一条计划项移到另一天；不动卡片/题目，只改日期。 */
    suspend fun movePlanItem(itemId: String, toDate: LocalDate): Result<Unit> = runCatching {
        val items = repo.plansFrom(LocalDate.now().minusDays(90))
        val item = items.firstOrNull { it.id == itemId }
            ?: throw IllegalStateException("计划项不存在，可能已被重排。")
        repo.updatePlanDate(item.id, toDate)
    }

    suspend fun deleteExamTarget(id: String): Result<Unit> = runCatching {
        repo.deleteExamTarget(id)
    }

    suspend fun clearAll(): Result<Unit> = runCatching {
        repo.clearAll()
        reviewLogStore.clear()
    }

    private fun feedbackOf(grade: ReviewGrade, mastery: Double): String {
        val pct = (mastery * 100).roundToInt()
        return when (grade) {
            ReviewGrade.AGAIN -> "没关系，这张卡明天再来。当前掌握度 $pct%。"
            ReviewGrade.HARD -> "有点吃力，但记住了。掌握度 $pct%。"
            ReviewGrade.GOOD -> "不错，按遗忘曲线安排下次复习。掌握度 $pct%。"
            ReviewGrade.EASY -> "很稳，下次会隔更久。掌握度 $pct%。"
        }
    }

    private fun computeStreak(items: List<PlanItem>, today: LocalDate): Int {
        val doneDates = items.filter { it.status == PlanItemStatus.DONE }
            .map { it.planDate }
            .toSet()
        var streak = 0
        var cursor = today
        while (doneDates.contains(cursor)) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    companion object {
        /** 供 UI 展示的"今天只做三件事"阈值：超过 5 项就折叠。 */
        const val FOCUS_ITEM_LIMIT: Int = 5
    }
}
