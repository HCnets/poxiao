package com.poxiao.app.zhijing.data.repository

import androidx.room.withTransaction
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.data.local.entity.AnswerRecordEntity
import com.poxiao.app.zhijing.data.local.entity.ExamPointEntity
import com.poxiao.app.zhijing.data.local.entity.ExamTargetEntity
import com.poxiao.app.zhijing.data.local.entity.KnowledgeCardEntity
import com.poxiao.app.zhijing.data.local.entity.MemoryStateEntity
import com.poxiao.app.zhijing.data.local.entity.PlanItemEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionEntity
import com.poxiao.app.zhijing.domain.model.AnswerRecord
import com.poxiao.app.zhijing.domain.model.AnswerStats
import com.poxiao.app.zhijing.domain.model.ExamPoint
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.QuestionType
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.SourceType
import com.poxiao.app.zhijing.domain.repo.ZhijingRepository
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/**
 * 知径仓储的 Room 实现。
 *
 * 设计要点：
 * - 所有跨表操作（删笔记级联、落计划、清库）都放在事务里；
 * - 枚举以 name 存储，读回时容错（未知值回退默认），避免老数据导致崩溃；
 * - exportJson/importJson 用于本地备份与答辩演示，不涉及网络。
 */
class RoomZhijingRepository(
    private val db: ZhijingDatabase,
) : ZhijingRepository {

    private val cardDao get() = db.cardDao()
    private val questionDao get() = db.questionDao()
    private val memoryDao get() = db.memoryDao()
    private val answerDao get() = db.answerDao()
    private val examDao get() = db.examDao()
    private val planDao get() = db.planDao()

    // ---- 知识卡 ----

    override suspend fun upsertCards(cards: List<KnowledgeCard>) {
        if (cards.isEmpty()) return
        cardDao.upsert(cards.map { it.toEntity() })
    }

    override suspend fun cardsForNote(noteId: String): List<KnowledgeCard> =
        cardDao.forNote(noteId).map { it.toDomain() }

    override suspend fun allCards(): List<KnowledgeCard> = cardDao.all().map { it.toDomain() }

    override suspend fun card(cardId: String): KnowledgeCard? = cardDao.byId(cardId)?.toDomain()

    override suspend fun deleteCardsForNote(noteId: String) {
        db.withTransaction {
            val ids = cardDao.idsForNote(noteId)
            if (ids.isEmpty()) return@withTransaction
            questionDao.deleteForCards(ids)
            memoryDao.deleteForCards(ids)
            answerDao.deleteForCards(ids)
            planDao.deleteForCards(ids)
            cardDao.deleteByIds(ids)
        }
    }

    // ---- 题目 ----

    override suspend fun upsertQuestions(questions: List<Question>) {
        if (questions.isEmpty()) return
        questionDao.upsert(questions.map { it.toEntity() })
    }

    override suspend fun questionsForCard(cardId: String): List<Question> =
        questionDao.forCard(cardId).map { it.toDomain() }

    override suspend fun question(questionId: String): Question? =
        questionDao.byId(questionId)?.toDomain()

    // ---- 记忆状态 ----

    override suspend fun memoryState(cardId: String): MemoryState? =
        memoryDao.byCard(cardId)?.toDomain()

    override suspend fun upsertMemoryState(state: MemoryState) {
        memoryDao.upsert(state.toEntity())
    }

    override suspend fun memoryStates(): List<MemoryState> = memoryDao.all().map { it.toDomain() }

    // ---- 作答 ----

    override suspend fun saveAnswer(record: AnswerRecord) {
        answerDao.insert(record.toEntity())
    }

    override suspend fun answerStats(cardId: String): AnswerStats {
        val row = answerDao.stats(cardId)
        return AnswerStats(
            cardId = cardId,
            total = row.total,
            correct = row.correct,
            avgLatencyMs = row.avgLatencyMs.toLong(),
            lastAnsweredAt = row.lastAnsweredAt,
        )
    }

    override suspend fun recentAnswers(cardId: String, limit: Int): List<AnswerRecord> =
        answerDao.recent(cardId, limit).map { it.toDomain() }

    // ---- 考试 ----

    override suspend fun examTargets(): List<ExamTarget> = examDao.targets().map { it.toDomain() }

    override suspend fun examTarget(id: String): ExamTarget? = examDao.target(id)?.toDomain()

    override suspend fun upsertExamTarget(target: ExamTarget) {
        examDao.upsertTarget(target.toEntity())
    }

    override suspend fun deleteExamTarget(id: String) {
        db.withTransaction {
            examDao.deletePoints(id)
            examDao.deleteTarget(id)
        }
    }

    override suspend fun examPoints(targetId: String): List<ExamPoint> =
        examDao.points(targetId).map { it.toDomain() }

    override suspend fun upsertExamPoints(points: List<ExamPoint>) {
        if (points.isEmpty()) return
        examDao.upsertPoints(points.map { it.toEntity() })
    }

    // ---- 计划 ----

    override suspend fun replacePlan(dates: List<LocalDate>, items: List<PlanItem>) {
        db.withTransaction {
            if (dates.isNotEmpty()) planDao.deleteDays(dates.map { it.toEpochDay() })
            if (items.isNotEmpty()) planDao.insert(items.map { it.toEntity() })
        }
    }

    override suspend fun planFor(date: LocalDate): List<PlanItem> =
        planDao.forDay(date.toEpochDay()).map { it.toDomain() }

    override suspend fun plansFrom(date: LocalDate): List<PlanItem> =
        planDao.fromDay(date.toEpochDay()).map { it.toDomain() }

    override suspend fun updatePlanItem(item: PlanItem) {
        planDao.updateStatus(item.id, item.status.name)
    }

    override suspend fun updatePlanDate(itemId: String, date: LocalDate) {
        planDao.updateDate(itemId, date.toEpochDay())
    }

    // ---- 维护 ----

    override suspend fun clearAll() {
        db.withTransaction {
            planDao.clear()
            answerDao.clear()
            memoryDao.clear()
            questionDao.clear()
            cardDao.clear()
            examDao.clearPoints()
            examDao.clearTargets()
        }
    }

    override suspend fun exportJson(): String {
        val root = JSONObject()
        root.put("schema", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("cards", JSONArray(cardDao.all().map { it.toJson() }))
        root.put("questions", JSONArray(questionDao.allForExport().map { it.toJson() }))
        root.put("memory", JSONArray(memoryDao.all().map { it.toJson() }))
        root.put("answers", JSONArray(answerDao.allForExport().map { it.toJson() }))
        root.put("targets", JSONArray(examDao.targets().map { it.toJson() }))
        root.put("points", JSONArray(examDao.allPointsForExport().map { it.toJson() }))
        root.put("plan", JSONArray(planDao.allForExport().map { it.toJson() }))
        return root.toString(2)
    }

    override suspend fun importJson(json: String) {
        val root = JSONObject(json)
        val schema = root.optInt("schema", 0)
        require(schema == 1) { "不支持的备份版本：$schema" }
        db.withTransaction {
            planDao.clear()
            answerDao.clear()
            memoryDao.clear()
            questionDao.clear()
            cardDao.clear()
            examDao.clearPoints()
            examDao.clearTargets()

            root.optJSONArray("cards")?.let { arr ->
                cardDao.upsert(arr.objects().map { it.toCardEntity() })
            }
            root.optJSONArray("questions")?.let { arr ->
                questionDao.upsert(arr.objects().map { it.toQuestionEntity() })
            }
            root.optJSONArray("memory")?.let { arr ->
                arr.objects().forEach { memoryDao.upsert(it.toMemoryEntity()) }
            }
            root.optJSONArray("answers")?.let { arr ->
                arr.objects().forEach { answerDao.insert(it.toAnswerEntity()) }
            }
            root.optJSONArray("targets")?.let { arr ->
                arr.objects().forEach { examDao.upsertTarget(it.toExamTargetEntity()) }
            }
            root.optJSONArray("points")?.let { arr ->
                if (arr.length() > 0) examDao.upsertPoints(arr.objects().map { it.toExamPointEntity() })
            }
            root.optJSONArray("plan")?.let { arr ->
                if (arr.length() > 0) planDao.insert(arr.objects().map { it.toPlanItemEntity() })
            }
        }
    }
}

// ---------------------------------------------------------------------------
// JSON 辅助
// ---------------------------------------------------------------------------

private fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray.strings(): List<String> =
    (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }

// ---------------------------------------------------------------------------
// Entity ↔ Domain
// ---------------------------------------------------------------------------

private fun KnowledgeCardEntity.toDomain(): KnowledgeCard = KnowledgeCard(
    id = id,
    noteId = noteId,
    courseName = courseName,
    chapter = chapter,
    title = title,
    summary = summary,
    sourceExcerpt = sourceExcerpt,
    sourceStart = sourceStart,
    sourceEnd = sourceEnd,
    importance = importance,
    difficulty = difficulty,
    tags = runCatching { JSONArray(tagsJson).strings() }.getOrDefault(emptyList()),
    createdAt = createdAt,
)

private fun KnowledgeCard.toEntity(): KnowledgeCardEntity = KnowledgeCardEntity(
    id = id,
    noteId = noteId,
    courseName = courseName,
    chapter = chapter,
    title = title,
    summary = summary,
    sourceExcerpt = sourceExcerpt,
    sourceStart = sourceStart,
    sourceEnd = sourceEnd,
    importance = importance,
    difficulty = difficulty,
    tagsJson = JSONArray(tags).toString(),
    createdAt = createdAt,
)

private fun QuestionEntity.toDomain(): Question = Question(
    id = id,
    cardId = cardId,
    type = runCatching { QuestionType.valueOf(type) }.getOrDefault(QuestionType.CLOZE),
    stem = stem,
    answer = answer,
    options = runCatching { JSONArray(optionsJson).strings() }.getOrDefault(emptyList()),
    explanation = explanation,
    sourceExcerpt = sourceExcerpt,
    difficulty = difficulty,
    verified = verified,
    generator = generator,
    createdAt = createdAt,
)

private fun Question.toEntity(): QuestionEntity = QuestionEntity(
    id = id,
    cardId = cardId,
    type = type.name,
    stem = stem,
    answer = answer,
    optionsJson = JSONArray(options).toString(),
    explanation = explanation,
    sourceExcerpt = sourceExcerpt,
    difficulty = difficulty,
    verified = verified,
    generator = generator,
    createdAt = createdAt,
)

private fun MemoryStateEntity.toDomain(): MemoryState = MemoryState(
    cardId = cardId,
    stability = stability,
    difficulty = difficulty,
    dueAt = dueAt,
    lastReviewAt = lastReviewAt,
    reps = reps,
    lapses = lapses,
    mastery = mastery,
    updatedAt = updatedAt,
)

private fun MemoryState.toEntity(): MemoryStateEntity = MemoryStateEntity(
    cardId = cardId,
    stability = stability,
    difficulty = difficulty,
    dueAt = dueAt,
    lastReviewAt = lastReviewAt,
    reps = reps,
    lapses = lapses,
    mastery = mastery,
    updatedAt = updatedAt,
)

private fun AnswerRecordEntity.toDomain(): AnswerRecord = AnswerRecord(
    id = id,
    questionId = questionId,
    cardId = cardId,
    grade = ReviewGrade.from(grade),
    correct = correct,
    latencyMs = latencyMs,
    answeredAt = answeredAt,
)

private fun AnswerRecord.toEntity(): AnswerRecordEntity = AnswerRecordEntity(
    id = id,
    questionId = questionId,
    cardId = cardId,
    grade = grade.value,
    correct = correct,
    latencyMs = latencyMs,
    answeredAt = answeredAt,
)

private fun ExamTargetEntity.toDomain(): ExamTarget = ExamTarget(
    id = id,
    title = title,
    courseName = courseName,
    examDate = LocalDate.ofEpochDay(examDateEpochDay),
    dailyMinutes = dailyMinutes,
    sourceEventId = sourceEventId,
    createdAt = createdAt,
)

private fun ExamTarget.toEntity(): ExamTargetEntity = ExamTargetEntity(
    id = id,
    title = title,
    courseName = courseName,
    examDateEpochDay = examDate.toEpochDay(),
    dailyMinutes = dailyMinutes,
    sourceEventId = sourceEventId,
    createdAt = createdAt,
)

private fun ExamPointEntity.toDomain(): ExamPoint = ExamPoint(
    id = id,
    examTargetId = examTargetId,
    year = year,
    courseName = courseName,
    cardId = cardId,
    weight = weight,
    sourceType = runCatching { SourceType.valueOf(sourceType) }.getOrDefault(SourceType.SELF_BUILT),
    sourceRef = sourceRef,
)

private fun ExamPoint.toEntity(): ExamPointEntity = ExamPointEntity(
    id = id,
    examTargetId = examTargetId,
    year = year,
    courseName = courseName,
    cardId = cardId,
    weight = weight,
    sourceType = sourceType.name,
    sourceRef = sourceRef,
)

private fun PlanItemEntity.toDomain(): PlanItem = PlanItem(
    id = id,
    planDate = LocalDate.ofEpochDay(planDateEpochDay),
    cardId = cardId,
    questionId = questionId,
    kind = runCatching { PlanItemKind.valueOf(kind) }.getOrDefault(PlanItemKind.REVIEW),
    minutes = minutes,
    priority = priority,
    reason = reason,
    status = runCatching { PlanItemStatus.valueOf(status) }.getOrDefault(PlanItemStatus.PENDING),
)

private fun PlanItem.toEntity(): PlanItemEntity = PlanItemEntity(
    id = id,
    planDateEpochDay = planDate.toEpochDay(),
    cardId = cardId,
    questionId = questionId,
    kind = kind.name,
    minutes = minutes,
    priority = priority,
    reason = reason,
    status = status.name,
)

// ---------------------------------------------------------------------------
// Entity ↔ JSON（备份/导入）
// ---------------------------------------------------------------------------

private fun KnowledgeCardEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("noteId", noteId); put("courseName", courseName)
    putOpt("chapter", chapter); put("title", title); put("summary", summary)
    put("sourceExcerpt", sourceExcerpt); put("sourceStart", sourceStart)
    put("sourceEnd", sourceEnd); put("importance", importance)
    put("difficulty", difficulty); put("tagsJson", tagsJson); put("createdAt", createdAt)
}

private fun JSONObject.toCardEntity(): KnowledgeCardEntity = KnowledgeCardEntity(
    id = getString("id"),
    noteId = getString("noteId"),
    courseName = optString("courseName", ""),
    chapter = optString("chapter", "").takeIf { it.isNotBlank() },
    title = optString("title", ""),
    summary = optString("summary", ""),
    sourceExcerpt = optString("sourceExcerpt", ""),
    sourceStart = optInt("sourceStart", 0),
    sourceEnd = optInt("sourceEnd", 0),
    importance = optInt("importance", 2),
    difficulty = optInt("difficulty", 3),
    tagsJson = optString("tagsJson", "[]"),
    createdAt = optLong("createdAt", 0L),
)

private fun QuestionEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("cardId", cardId); put("type", type); put("stem", stem)
    put("answer", answer); put("optionsJson", optionsJson); put("explanation", explanation)
    put("sourceExcerpt", sourceExcerpt); put("difficulty", difficulty)
    put("verified", verified); put("generator", generator); put("createdAt", createdAt)
}

private fun JSONObject.toQuestionEntity(): QuestionEntity = QuestionEntity(
    id = getString("id"),
    cardId = getString("cardId"),
    type = optString("type", QuestionType.CLOZE.name),
    stem = optString("stem", ""),
    answer = optString("answer", ""),
    optionsJson = optString("optionsJson", "[]"),
    explanation = optString("explanation", ""),
    sourceExcerpt = optString("sourceExcerpt", ""),
    difficulty = optInt("difficulty", 3),
    verified = optBoolean("verified", false),
    generator = optString("generator", "rule-v1"),
    createdAt = optLong("createdAt", 0L),
)

private fun MemoryStateEntity.toJson(): JSONObject = JSONObject().apply {
    put("cardId", cardId); put("stability", stability); put("difficulty", difficulty)
    put("dueAt", dueAt); putOpt("lastReviewAt", lastReviewAt); put("reps", reps)
    put("lapses", lapses); put("mastery", mastery); put("updatedAt", updatedAt)
}

private fun JSONObject.toMemoryEntity(): MemoryStateEntity = MemoryStateEntity(
    cardId = getString("cardId"),
    stability = optDouble("stability", 0.0),
    difficulty = optDouble("difficulty", 5.0),
    dueAt = optLong("dueAt", 0L),
    lastReviewAt = if (has("lastReviewAt") && !isNull("lastReviewAt")) optLong("lastReviewAt") else null,
    reps = optInt("reps", 0),
    lapses = optInt("lapses", 0),
    mastery = optDouble("mastery", 0.0),
    updatedAt = optLong("updatedAt", 0L),
)

private fun AnswerRecordEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("questionId", questionId); put("cardId", cardId)
    put("grade", grade); put("correct", correct); put("latencyMs", latencyMs)
    put("answeredAt", answeredAt)
}

private fun JSONObject.toAnswerEntity(): AnswerRecordEntity = AnswerRecordEntity(
    id = getString("id"),
    questionId = getString("questionId"),
    cardId = getString("cardId"),
    grade = optInt("grade", 3),
    correct = optBoolean("correct", false),
    latencyMs = optLong("latencyMs", 0L),
    answeredAt = optLong("answeredAt", 0L),
)

private fun ExamTargetEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("title", title); put("courseName", courseName)
    put("examDateEpochDay", examDateEpochDay); put("dailyMinutes", dailyMinutes)
    putOpt("sourceEventId", sourceEventId); put("createdAt", createdAt)
}

private fun JSONObject.toExamTargetEntity(): ExamTargetEntity = ExamTargetEntity(
    id = getString("id"),
    title = optString("title", ""),
    courseName = optString("courseName", ""),
    examDateEpochDay = optLong("examDateEpochDay", 0L),
    dailyMinutes = optInt("dailyMinutes", 20),
    sourceEventId = optString("sourceEventId", "").takeIf { it.isNotBlank() },
    createdAt = optLong("createdAt", 0L),
)

private fun ExamPointEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("examTargetId", examTargetId); put("year", year)
    put("courseName", courseName); putOpt("cardId", cardId); put("weight", weight)
    put("sourceType", sourceType); put("sourceRef", sourceRef)
}

private fun JSONObject.toExamPointEntity(): ExamPointEntity = ExamPointEntity(
    id = getString("id"),
    examTargetId = getString("examTargetId"),
    year = optInt("year", 2026),
    courseName = optString("courseName", ""),
    cardId = optString("cardId", "").takeIf { it.isNotBlank() },
    weight = optDouble("weight", 1.0),
    sourceType = optString("sourceType", SourceType.SELF_BUILT.name),
    sourceRef = optString("sourceRef", ""),
)

private fun PlanItemEntity.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("planDateEpochDay", planDateEpochDay); put("cardId", cardId)
    putOpt("questionId", questionId); put("kind", kind); put("minutes", minutes)
    put("priority", priority); put("reason", reason); put("status", status)
}

private fun JSONObject.toPlanItemEntity(): PlanItemEntity = PlanItemEntity(
    id = getString("id"),
    planDateEpochDay = optLong("planDateEpochDay", 0L),
    cardId = getString("cardId"),
    questionId = optString("questionId", "").takeIf { it.isNotBlank() },
    kind = optString("kind", PlanItemKind.REVIEW.name),
    minutes = optInt("minutes", 5),
    priority = optDouble("priority", 1.0),
    reason = optString("reason", ""),
    status = optString("status", PlanItemStatus.PENDING.name),
)
