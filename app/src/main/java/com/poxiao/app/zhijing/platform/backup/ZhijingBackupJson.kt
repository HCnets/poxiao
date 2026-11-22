package com.poxiao.app.zhijing.platform.backup

import com.poxiao.app.zhijing.data.local.entity.AnswerRecordEntity
import com.poxiao.app.zhijing.data.local.entity.ExamPointEntity
import com.poxiao.app.zhijing.data.local.entity.ExamTargetEntity
import com.poxiao.app.zhijing.data.local.entity.ImportJobEntity
import com.poxiao.app.zhijing.data.local.entity.KnowledgeCardEntity
import com.poxiao.app.zhijing.data.local.entity.KnowledgeTagEntity
import com.poxiao.app.zhijing.data.local.entity.MemoryStateEntity
import com.poxiao.app.zhijing.data.local.entity.MockAnswerEntity
import com.poxiao.app.zhijing.data.local.entity.MockAttemptEntity
import com.poxiao.app.zhijing.data.local.entity.MockPaperEntity
import com.poxiao.app.zhijing.data.local.entity.PaperEntity
import com.poxiao.app.zhijing.data.local.entity.PaperQuestionEntity
import com.poxiao.app.zhijing.data.local.entity.PlanItemEntity
import com.poxiao.app.zhijing.data.local.entity.PlanItemV2Entity
import com.poxiao.app.zhijing.data.local.entity.QuestionEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionTagEntity
import com.poxiao.app.zhijing.data.local.entity.ReviewLogEntity
import com.poxiao.app.zhijing.data.local.entity.TagCardLinkEntity
import com.poxiao.app.zhijing.platform.json.JsonTypeException
import com.poxiao.app.zhijing.platform.json.JsonValue
import com.poxiao.app.zhijing.platform.json.MiniJson
import com.poxiao.app.zhijing.platform.json.MiniJsonParseException
import com.poxiao.app.zhijing.platform.json.arrayOrEmpty
import com.poxiao.app.zhijing.platform.json.bool
import com.poxiao.app.zhijing.platform.json.double
import com.poxiao.app.zhijing.platform.json.int
import com.poxiao.app.zhijing.platform.json.jsonBool
import com.poxiao.app.zhijing.platform.json.jsonDouble
import com.poxiao.app.zhijing.platform.json.jsonInt
import com.poxiao.app.zhijing.platform.json.jsonLong
import com.poxiao.app.zhijing.platform.json.jsonNullableBool
import com.poxiao.app.zhijing.platform.json.jsonNullableDouble
import com.poxiao.app.zhijing.platform.json.jsonNullableInt
import com.poxiao.app.zhijing.platform.json.jsonNullableLong
import com.poxiao.app.zhijing.platform.json.jsonNullableString
import com.poxiao.app.zhijing.platform.json.jsonString
import com.poxiao.app.zhijing.platform.json.long
import com.poxiao.app.zhijing.platform.json.nullableBool
import com.poxiao.app.zhijing.platform.json.nullableDouble
import com.poxiao.app.zhijing.platform.json.nullableInt
import com.poxiao.app.zhijing.platform.json.nullableLong
import com.poxiao.app.zhijing.platform.json.nullableString
import com.poxiao.app.zhijing.platform.json.objOf
import com.poxiao.app.zhijing.platform.json.requireObject
import com.poxiao.app.zhijing.platform.json.requireString
import com.poxiao.app.zhijing.platform.json.string

/**
 * 知径备份 JSON 编解码器（schema v2）。
 *
 * 兼容性：
 * - v1：旧 `RoomZhijingRepository.exportJson()` 的 7 张核心表（schema=1）；
 * - v2：在 v1 基础上加入复习日志、计划 v2、拖拽审计、真题库 12 张表。
 *
 * 版本策略：
 * - `schema > CURRENT_SCHEMA` 一律拒绝，不允许“猜着恢复”；
 * - `schema = 1` 可以恢复，缺失的 v2 表按空表处理；
 * - 未知字段忽略，便于未来只增字段的向后兼容；
 * - `counts` 只是摘要，不作为恢复依据，也不参与校验。
 */
object ZhijingBackupJson {

    const val FORMAT: String = "zhijing-backup"
    const val CURRENT_SCHEMA: Int = 2
    val SUPPORTED_SCHEMAS: IntRange = 1..CURRENT_SCHEMA

    data class Decoded(
        val schemaVersion: Int,
        val exportedAt: Long,
        val snapshot: ZhijingBackupSnapshot,
    )

    fun encode(
        snapshot: ZhijingBackupSnapshot,
        exportedAt: Long,
        appVersion: String,
        pretty: Boolean = true,
    ): String {
        val root = objOf {
            put("format", jsonString(FORMAT))
            put("schema", jsonInt(CURRENT_SCHEMA))
            put("appVersion", jsonString(appVersion))
            put("exportedAt", jsonLong(exportedAt))
            put("counts", snapshot.counts.toJson())
            put("targets", snapshot.targets.toJsonArray { it.toJson() })
            put("points", snapshot.examPoints.toJsonArray { it.toJson() })
            put("cards", snapshot.cards.toJsonArray { it.toJson() })
            put("questions", snapshot.questions.toJsonArray { it.toJson() })
            put("memory", snapshot.memoryStates.toJsonArray { it.toJson() })
            put("answers", snapshot.answers.toJsonArray { it.toJson() })
            put("plan", snapshot.planItems.toJsonArray { it.toJson() })
            put("reviewLogs", snapshot.reviewLogs.toJsonArray { it.toJson() })
            put("planV2", snapshot.planV2.toJsonArray { it.toJson() })
            put("planOverrides", snapshot.planOverrides.toJsonArray { it.toJson() })
            put("papers", snapshot.papers.toJsonArray { it.toJson() })
            put("paperQuestions", snapshot.paperQuestions.toJsonArray { it.toJson() })
            put("paperTags", snapshot.paperTags.toJsonArray { it.toJson() })
            put("paperTagCards", snapshot.paperTagCards.toJsonArray { it.toJson() })
            put("paperQuestionTags", snapshot.paperQuestionTags.toJsonArray { it.toJson() })
            put("mockPapers", snapshot.mockPapers.toJsonArray { it.toJson() })
            put("mockAttempts", snapshot.mockAttempts.toJsonArray { it.toJson() })
            put("mockAnswers", snapshot.mockAnswers.toJsonArray { it.toJson() })
            put("importJobs", snapshot.importJobs.toJsonArray { it.toJson() })
        }
        return MiniJson.stringify(root, pretty)
    }

    fun decode(text: String): Decoded {
        val rootValue = try {
            MiniJson.parse(text)
        } catch (e: MiniJsonParseException) {
            throw ZhijingBackupException.CorruptedJson(e.message ?: "JSON 语法错误", e)
        }
        val root = try {
            rootValue.requireObject("$")
        } catch (e: JsonTypeException) {
            throw ZhijingBackupException.CorruptedJson(e.message ?: "备份根节点必须是对象", e)
        }

        val schema = try {
            root.int("schema", "$")
        } catch (e: JsonTypeException) {
            throw ZhijingBackupException.CorruptedJson(e.message ?: "缺少 schema 版本号", e)
        }
        if (schema <= 0) {
            throw ZhijingBackupException.CorruptedJson("schema 版本号必须为正整数，实际为 $schema")
        }
        if (schema > CURRENT_SCHEMA) {
            throw ZhijingBackupException.FutureSchema(found = schema, current = CURRENT_SCHEMA)
        }
        if (schema !in SUPPORTED_SCHEMAS) {
            throw ZhijingBackupException.UnsupportedSchema(found = schema, supported = SUPPORTED_SCHEMAS)
        }

        val formatNode = root["format"]
        if (formatNode != null && formatNode !is JsonValue.Str) {
            throw ZhijingBackupException.CorruptedJson("format 字段必须是字符串")
        }
        val format = if (formatNode is JsonValue.Str) formatNode.value else null
        if (format != null && format != FORMAT) {
            throw ZhijingBackupException.CorruptedJson(
                "不是知径备份：format=$format，期望 \"$FORMAT\"",
            )
        }
        if (schema >= 2 && format != FORMAT) {
            throw ZhijingBackupException.CorruptedJson(
                "schema=$schema 的备份缺少 format=\"$FORMAT\" 标识",
            )
        }

        return try {
            val exportedAt = root.long("exportedAt", "$", 0L)
            val snapshot = ZhijingBackupSnapshot(
                targets = root.arrayOrEmpty("targets", "$").mapIndexed { i, node ->
                    node.toExamTarget("$.targets[$i]")
                },
                examPoints = root.arrayAlias("points", "examPoints", "$").mapIndexed { i, node ->
                    node.toExamPoint("$.points[$i]")
                },
                cards = root.arrayOrEmpty("cards", "$").mapIndexed { i, node ->
                    node.toCard("$.cards[$i]")
                },
                questions = root.arrayOrEmpty("questions", "$").mapIndexed { i, node ->
                    node.toQuestion("$.questions[$i]")
                },
                memoryStates = root.arrayAlias("memory", "memoryStates", "$").mapIndexed { i, node ->
                    node.toMemoryState("$.memory[$i]")
                },
                answers = root.arrayOrEmpty("answers", "$").mapIndexed { i, node ->
                    node.toAnswer("$.answers[$i]")
                },
                planItems = root.arrayOrEmpty("plan", "$").mapIndexed { i, node ->
                    node.toPlanItem("$.plan[$i]")
                },
                reviewLogs = root.arrayOrEmpty("reviewLogs", "$").mapIndexed { i, node ->
                    node.toReviewLog("$.reviewLogs[$i]")
                },
                planV2 = root.arrayOrEmpty("planV2", "$").mapIndexed { i, node ->
                    node.toPlanItemV2("$.planV2[$i]")
                },
                planOverrides = root.arrayOrEmpty("planOverrides", "$").mapIndexed { i, node ->
                    node.toPlanOverride("$.planOverrides[$i]")
                },
                papers = root.arrayOrEmpty("papers", "$").mapIndexed { i, node ->
                    node.toPaper("$.papers[$i]")
                },
                paperQuestions = root.arrayOrEmpty("paperQuestions", "$").mapIndexed { i, node ->
                    node.toPaperQuestion("$.paperQuestions[$i]")
                },
                paperTags = root.arrayOrEmpty("paperTags", "$").mapIndexed { i, node ->
                    node.toPaperTag("$.paperTags[$i]")
                },
                paperTagCards = root.arrayOrEmpty("paperTagCards", "$").mapIndexed { i, node ->
                    node.toPaperTagCard("$.paperTagCards[$i]")
                },
                paperQuestionTags = root.arrayOrEmpty("paperQuestionTags", "$").mapIndexed { i, node ->
                    node.toPaperQuestionTag("$.paperQuestionTags[$i]")
                },
                mockPapers = root.arrayOrEmpty("mockPapers", "$").mapIndexed { i, node ->
                    node.toMockPaper("$.mockPapers[$i]")
                },
                mockAttempts = root.arrayOrEmpty("mockAttempts", "$").mapIndexed { i, node ->
                    node.toMockAttempt("$.mockAttempts[$i]")
                },
                mockAnswers = root.arrayOrEmpty("mockAnswers", "$").mapIndexed { i, node ->
                    node.toMockAnswer("$.mockAnswers[$i]")
                },
                importJobs = root.arrayOrEmpty("importJobs", "$").mapIndexed { i, node ->
                    node.toImportJob("$.importJobs[$i]")
                },
            )
            ZhijingBackupValidator.validate(snapshot)
            Decoded(schemaVersion = schema, exportedAt = exportedAt, snapshot = snapshot)
        } catch (e: JsonTypeException) {
            throw ZhijingBackupException.CorruptedJson(e.message ?: "备份字段类型错误", e)
        }
    }

    fun summary(decoded: Decoded): ZhijingBackupSummary = ZhijingBackupSummary(
        format = FORMAT,
        schemaVersion = decoded.schemaVersion,
        exportedAt = decoded.exportedAt,
        counts = decoded.snapshot.counts,
    )
}

// ---------------------------------------------------------------------------
// 顶层辅助
// ---------------------------------------------------------------------------

private fun JsonValue.Obj.arrayAlias(
    primary: String,
    fallback: String,
    path: String,
): List<JsonValue.Obj> =
    if (has(primary)) arrayOrEmpty(primary, path) else arrayOrEmpty(fallback, path)

private fun <T> List<T>.toJsonArray(mapper: (T) -> JsonValue.Obj): JsonValue.Arr =
    JsonValue.Arr(map(mapper))

private fun ZhijingBackupCounts.toJson(): JsonValue.Obj = objOf {
    put("targets", jsonInt(targets))
    put("examPoints", jsonInt(examPoints))
    put("cards", jsonInt(cards))
    put("questions", jsonInt(questions))
    put("memoryStates", jsonInt(memoryStates))
    put("answers", jsonInt(answers))
    put("planItems", jsonInt(planItems))
    put("reviewLogs", jsonInt(reviewLogs))
    put("planV2", jsonInt(planV2))
    put("planOverrides", jsonInt(planOverrides))
    put("papers", jsonInt(papers))
    put("paperQuestions", jsonInt(paperQuestions))
    put("paperTags", jsonInt(paperTags))
    put("paperTagCards", jsonInt(paperTagCards))
    put("paperQuestionTags", jsonInt(paperQuestionTags))
    put("mockPapers", jsonInt(mockPapers))
    put("mockAttempts", jsonInt(mockAttempts))
    put("mockAnswers", jsonInt(mockAnswers))
    put("importJobs", jsonInt(importJobs))
}

// ---------------------------------------------------------------------------
// 编码：实体 → JSON
// ---------------------------------------------------------------------------

private fun ExamTargetEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("title", jsonString(title))
    put("courseName", jsonString(courseName))
    put("examDateEpochDay", jsonLong(examDateEpochDay))
    put("dailyMinutes", jsonInt(dailyMinutes))
    put("sourceEventId", jsonNullableString(sourceEventId))
    put("createdAt", jsonLong(createdAt))
}

private fun ExamPointEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("examTargetId", jsonString(examTargetId))
    put("year", jsonInt(year))
    put("courseName", jsonString(courseName))
    put("cardId", jsonNullableString(cardId))
    put("weight", jsonDouble(weight))
    put("sourceType", jsonString(sourceType))
    put("sourceRef", jsonString(sourceRef))
}

private fun KnowledgeCardEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("noteId", jsonString(noteId))
    put("courseName", jsonString(courseName))
    put("chapter", jsonNullableString(chapter))
    put("title", jsonString(title))
    put("summary", jsonString(summary))
    put("sourceExcerpt", jsonString(sourceExcerpt))
    put("sourceStart", jsonInt(sourceStart))
    put("sourceEnd", jsonInt(sourceEnd))
    put("importance", jsonInt(importance))
    put("difficulty", jsonInt(difficulty))
    put("tagsJson", jsonString(tagsJson))
    put("createdAt", jsonLong(createdAt))
}

private fun QuestionEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("cardId", jsonString(cardId))
    put("type", jsonString(type))
    put("stem", jsonString(stem))
    put("answer", jsonString(answer))
    put("optionsJson", jsonString(optionsJson))
    put("explanation", jsonString(explanation))
    put("sourceExcerpt", jsonString(sourceExcerpt))
    put("difficulty", jsonInt(difficulty))
    put("verified", jsonBool(verified))
    put("generator", jsonString(generator))
    put("createdAt", jsonLong(createdAt))
}

private fun MemoryStateEntity.toJson(): JsonValue.Obj = objOf {
    put("cardId", jsonString(cardId))
    put("stability", jsonDouble(stability))
    put("difficulty", jsonDouble(difficulty))
    put("dueAt", jsonLong(dueAt))
    put("lastReviewAt", jsonNullableLong(lastReviewAt))
    put("reps", jsonInt(reps))
    put("lapses", jsonInt(lapses))
    put("mastery", jsonDouble(mastery))
    put("updatedAt", jsonLong(updatedAt))
}

private fun AnswerRecordEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("questionId", jsonString(questionId))
    put("cardId", jsonString(cardId))
    put("grade", jsonInt(grade))
    put("correct", jsonBool(correct))
    put("latencyMs", jsonLong(latencyMs))
    put("answeredAt", jsonLong(answeredAt))
}

private fun PlanItemEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("planDateEpochDay", jsonLong(planDateEpochDay))
    put("cardId", jsonString(cardId))
    put("questionId", jsonNullableString(questionId))
    put("kind", jsonString(kind))
    put("minutes", jsonInt(minutes))
    put("priority", jsonDouble(priority))
    put("reason", jsonString(reason))
    put("status", jsonString(status))
}

private fun ReviewLogEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("cardId", jsonString(cardId))
    put("rating", jsonInt(rating))
    put("stateBefore", jsonString(stateBefore))
    put("stabilityBefore", jsonDouble(stabilityBefore))
    put("difficultyBefore", jsonDouble(difficultyBefore))
    put("elapsedDays", jsonDouble(elapsedDays))
    put("scheduledDays", jsonInt(scheduledDays))
    put("stateAfter", jsonString(stateAfter))
    put("stabilityAfter", jsonDouble(stabilityAfter))
    put("difficultyAfter", jsonDouble(difficultyAfter))
    put("schedulerVersion", jsonString(schedulerVersion))
    put("reviewedAt", jsonLong(reviewedAt))
    put("latencyMs", jsonLong(latencyMs))
    put("sameDay", jsonBool(sameDay))
}

private fun PlanItemV2Entity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("targetId", jsonString(targetId))
    put("sourceId", jsonString(sourceId))
    put("planDateEpochDay", jsonLong(planDateEpochDay))
    put("startMinute", jsonInt(startMinute))
    put("endMinute", jsonInt(endMinute))
    put("locked", jsonBool(locked))
    put("sourceType", jsonString(sourceType))
    put("originDateEpochDay", jsonLong(originDateEpochDay))
    put("sortKey", jsonLong(sortKey))
    put("courseName", jsonString(courseName))
    put("kind", jsonString(kind))
    put("status", jsonString(status))
    put("reason", jsonString(reason))
    put("priority", jsonDouble(priority))
}

private fun PlanOverrideBackup.toJson(): JsonValue.Obj = objOf {
    put("targetId", jsonString(targetId))
    put("sourceId", jsonString(sourceId))
    put("fromDateEpochDay", jsonLong(fromDateEpochDay))
    put("toDateEpochDay", jsonLong(toDateEpochDay))
    put("fromStartMinute", jsonInt(fromStartMinute))
    put("toStartMinute", jsonInt(toStartMinute))
    put("sequence", jsonLong(sequence))
    put("undoneAt", jsonNullableLong(undoneAt))
}

private fun PaperEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("title", jsonString(title))
    put("courseName", jsonString(courseName))
    put("year", jsonNullableInt(year))
    put("examType", jsonString(examType))
    put("sourceType", jsonString(sourceType))
    put("license", jsonString(license))
    put("sourceUrl", jsonString(sourceUrl))
    put("fileHash", jsonNullableString(fileHash))
    put("parseStatus", jsonString(parseStatus))
    put("parseError", jsonNullableString(parseError))
    put("parserVersion", jsonString(parserVersion))
    put("assetPath", jsonString(assetPath))
    put("createdAt", jsonLong(createdAt))
    put("updatedAt", jsonLong(updatedAt))
}

private fun PaperQuestionEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("paperId", jsonString(paperId))
    put("number", jsonInt(number))
    put("originalNumber", jsonInt(originalNumber))
    put("type", jsonString(type))
    put("stem", jsonString(stem))
    put("optionsJson", jsonString(optionsJson))
    put("answer", jsonString(answer))
    put("acceptedAnswersJson", jsonString(acceptedAnswersJson))
    put("blankCount", jsonInt(blankCount))
    put("explanation", jsonString(explanation))
    put("score", jsonDouble(score))
    put("section", jsonString(section))
    put("reviewStatus", jsonString(reviewStatus))
    put("gradingMode", jsonString(gradingMode))
    put("parseWarningsJson", jsonString(parseWarningsJson))
    put("cardId", jsonNullableString(cardId))
    put("page", jsonNullableInt(page))
    put("bboxJson", jsonNullableString(bboxJson))
    put("verified", jsonBool(verified))
    put("duplicateOf", jsonNullableString(duplicateOf))
    put("difficulty", jsonInt(difficulty))
    put("createdAt", jsonLong(createdAt))
}

private fun KnowledgeTagEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("courseName", jsonString(courseName))
    put("chapter", jsonString(chapter))
    put("name", jsonString(name))
    put("aliasesJson", jsonString(aliasesJson))
    put("weight", jsonDouble(weight))
    put("syllabusRef", jsonString(syllabusRef))
    put("createdAt", jsonLong(createdAt))
}

private fun TagCardLinkEntity.toJson(): JsonValue.Obj = objOf {
    put("tagId", jsonString(tagId))
    put("cardId", jsonString(cardId))
    put("weight", jsonDouble(weight))
    put("mastery", jsonNullableDouble(mastery))
}

private fun QuestionTagEntity.toJson(): JsonValue.Obj = objOf {
    put("questionId", jsonString(questionId))
    put("tagId", jsonString(tagId))
    put("confidence", jsonDouble(confidence))
    put("source", jsonString(source))
}

private fun MockPaperEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("title", jsonString(title))
    put("courseName", jsonString(courseName))
    put("questionIdsJson", jsonString(questionIdsJson))
    put("totalScore", jsonDouble(totalScore))
    put("durationMinutes", jsonInt(durationMinutes))
    put("seed", jsonLong(seed))
    put("createdAt", jsonLong(createdAt))
}

private fun MockAttemptEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("mockPaperId", jsonString(mockPaperId))
    put("startedAt", jsonLong(startedAt))
    put("submittedAt", jsonNullableLong(submittedAt))
    put("objectiveScore", jsonDouble(objectiveScore))
    put("totalScore", jsonDouble(totalScore))
    put("manualPending", jsonInt(manualPending))
}

private fun MockAnswerEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("attemptId", jsonString(attemptId))
    put("questionId", jsonString(questionId))
    put("userAnswer", jsonString(userAnswer))
    put("awardedScore", jsonDouble(awardedScore))
    put("correct", jsonNullableBool(correct))
    put("gradingMode", jsonString(gradingMode))
    put("answeredAt", jsonLong(answeredAt))
}

private fun ImportJobEntity.toJson(): JsonValue.Obj = objOf {
    put("id", jsonString(id))
    put("fileName", jsonString(fileName))
    put("sourcePath", jsonString(sourcePath))
    put("fileHash", jsonString(fileHash))
    put("parserVersion", jsonString(parserVersion))
    put("status", jsonString(status))
    put("paperId", jsonNullableString(paperId))
    put("questionCount", jsonInt(questionCount))
    put("message", jsonString(message))
    put("createdAt", jsonLong(createdAt))
    put("finishedAt", jsonNullableLong(finishedAt))
}

// ---------------------------------------------------------------------------
// 解码：JSON → 实体
// ---------------------------------------------------------------------------

private fun JsonValue.Obj.toExamTarget(path: String): ExamTargetEntity = ExamTargetEntity(
    id = requireString("id", path),
    title = string("title", path),
    courseName = string("courseName", path),
    examDateEpochDay = long("examDateEpochDay", path),
    dailyMinutes = int("dailyMinutes", path, 20),
    sourceEventId = nullableString("sourceEventId", path),
    createdAt = long("createdAt", path),
)

private fun JsonValue.Obj.toExamPoint(path: String): ExamPointEntity = ExamPointEntity(
    id = requireString("id", path),
    examTargetId = string("examTargetId", path),
    year = int("year", path, 2026),
    courseName = string("courseName", path),
    cardId = nullableString("cardId", path),
    weight = double("weight", path, 1.0),
    sourceType = string("sourceType", path, "SELF_BUILT"),
    sourceRef = string("sourceRef", path),
)

private fun JsonValue.Obj.toCard(path: String): KnowledgeCardEntity = KnowledgeCardEntity(
    id = requireString("id", path),
    noteId = string("noteId", path),
    courseName = string("courseName", path),
    chapter = nullableString("chapter", path),
    title = string("title", path),
    summary = string("summary", path),
    sourceExcerpt = string("sourceExcerpt", path),
    sourceStart = int("sourceStart", path),
    sourceEnd = int("sourceEnd", path),
    importance = int("importance", path, 2),
    difficulty = int("difficulty", path, 3),
    tagsJson = string("tagsJson", path, "[]"),
    createdAt = long("createdAt", path),
)

private fun JsonValue.Obj.toQuestion(path: String): QuestionEntity = QuestionEntity(
    id = requireString("id", path),
    cardId = string("cardId", path),
    type = string("type", path, "CLOZE"),
    stem = string("stem", path),
    answer = string("answer", path),
    optionsJson = string("optionsJson", path, "[]"),
    explanation = string("explanation", path),
    sourceExcerpt = string("sourceExcerpt", path),
    difficulty = int("difficulty", path, 3),
    verified = bool("verified", path),
    generator = string("generator", path, "rule-v1"),
    createdAt = long("createdAt", path),
)

private fun JsonValue.Obj.toMemoryState(path: String): MemoryStateEntity = MemoryStateEntity(
    cardId = requireString("cardId", path),
    stability = double("stability", path),
    difficulty = double("difficulty", path, 5.0),
    dueAt = long("dueAt", path),
    lastReviewAt = nullableLong("lastReviewAt", path),
    reps = int("reps", path),
    lapses = int("lapses", path),
    mastery = double("mastery", path),
    updatedAt = long("updatedAt", path),
)

private fun JsonValue.Obj.toAnswer(path: String): AnswerRecordEntity = AnswerRecordEntity(
    id = requireString("id", path),
    questionId = string("questionId", path),
    cardId = string("cardId", path),
    grade = int("grade", path, 3),
    correct = bool("correct", path),
    latencyMs = long("latencyMs", path),
    answeredAt = long("answeredAt", path),
)

private fun JsonValue.Obj.toPlanItem(path: String): PlanItemEntity = PlanItemEntity(
    id = requireString("id", path),
    planDateEpochDay = long("planDateEpochDay", path),
    cardId = string("cardId", path),
    questionId = nullableString("questionId", path),
    kind = string("kind", path, "REVIEW"),
    minutes = int("minutes", path, 5),
    priority = double("priority", path, 1.0),
    reason = string("reason", path),
    status = string("status", path, "PENDING"),
)

private fun JsonValue.Obj.toReviewLog(path: String): ReviewLogEntity = ReviewLogEntity(
    id = requireString("id", path),
    cardId = string("cardId", path),
    rating = int("rating", path, 3),
    stateBefore = string("stateBefore", path, "new"),
    stabilityBefore = double("stabilityBefore", path),
    difficultyBefore = double("difficultyBefore", path, 5.0),
    elapsedDays = double("elapsedDays", path),
    scheduledDays = int("scheduledDays", path),
    stateAfter = string("stateAfter", path, "review"),
    stabilityAfter = double("stabilityAfter", path),
    difficultyAfter = double("difficultyAfter", path, 5.0),
    schedulerVersion = string("schedulerVersion", path, "fsrs6-v1"),
    reviewedAt = long("reviewedAt", path),
    latencyMs = long("latencyMs", path),
    sameDay = bool("sameDay", path),
)

private fun JsonValue.Obj.toPlanItemV2(path: String): PlanItemV2Entity = PlanItemV2Entity(
    id = requireString("id", path),
    targetId = string("targetId", path),
    sourceId = string("sourceId", path),
    planDateEpochDay = long("planDateEpochDay", path),
    startMinute = int("startMinute", path),
    endMinute = int("endMinute", path),
    locked = bool("locked", path),
    sourceType = string("sourceType", path, "AUTO"),
    originDateEpochDay = long("originDateEpochDay", path),
    sortKey = long("sortKey", path),
    courseName = string("courseName", path),
    kind = string("kind", path, "REVIEW"),
    status = string("status", path, "PENDING"),
    reason = string("reason", path),
    priority = double("priority", path),
)

private fun JsonValue.Obj.toPlanOverride(path: String): PlanOverrideBackup = PlanOverrideBackup(
    targetId = requireString("targetId", path),
    sourceId = requireString("sourceId", path),
    fromDateEpochDay = long("fromDateEpochDay", path),
    toDateEpochDay = long("toDateEpochDay", path),
    fromStartMinute = int("fromStartMinute", path),
    toStartMinute = int("toStartMinute", path),
    sequence = long("sequence", path),
    undoneAt = nullableLong("undoneAt", path),
)

private fun JsonValue.Obj.toPaper(path: String): PaperEntity = PaperEntity(
    id = requireString("id", path),
    title = string("title", path),
    courseName = string("courseName", path),
    year = nullableInt("year", path),
    examType = string("examType", path),
    sourceType = string("sourceType", path, "SELF_BUILT"),
    license = string("license", path),
    sourceUrl = string("sourceUrl", path),
    fileHash = nullableString("fileHash", path),
    parseStatus = string("parseStatus", path, "PENDING"),
    parseError = nullableString("parseError", path),
    parserVersion = string("parserVersion", path),
    assetPath = string("assetPath", path),
    createdAt = long("createdAt", path),
    updatedAt = long("updatedAt", path),
)

private fun JsonValue.Obj.toPaperQuestion(path: String): PaperQuestionEntity = PaperQuestionEntity(
    id = requireString("id", path),
    paperId = string("paperId", path),
    number = int("number", path, 1),
    originalNumber = int("originalNumber", path, 1),
    type = string("type", path, "UNKNOWN"),
    stem = string("stem", path),
    optionsJson = string("optionsJson", path, "[]"),
    answer = string("answer", path),
    acceptedAnswersJson = string("acceptedAnswersJson", path, "[]"),
    blankCount = int("blankCount", path),
    explanation = string("explanation", path),
    score = double("score", path),
    section = string("section", path),
    reviewStatus = string("reviewStatus", path, "PENDING"),
    gradingMode = string("gradingMode", path, "EXACT"),
    parseWarningsJson = string("parseWarningsJson", path, "[]"),
    cardId = nullableString("cardId", path),
    page = nullableInt("page", path),
    bboxJson = nullableString("bboxJson", path),
    verified = bool("verified", path),
    duplicateOf = nullableString("duplicateOf", path),
    difficulty = int("difficulty", path, 3),
    createdAt = long("createdAt", path),
)

private fun JsonValue.Obj.toPaperTag(path: String): KnowledgeTagEntity = KnowledgeTagEntity(
    id = requireString("id", path),
    courseName = string("courseName", path),
    chapter = string("chapter", path),
    name = string("name", path),
    aliasesJson = string("aliasesJson", path, "[]"),
    weight = double("weight", path, 1.0),
    syllabusRef = string("syllabusRef", path),
    createdAt = long("createdAt", path),
)

private fun JsonValue.Obj.toPaperTagCard(path: String): TagCardLinkEntity = TagCardLinkEntity(
    tagId = requireString("tagId", path),
    cardId = requireString("cardId", path),
    weight = double("weight", path, 1.0),
    mastery = nullableDouble("mastery", path),
)

private fun JsonValue.Obj.toPaperQuestionTag(path: String): QuestionTagEntity = QuestionTagEntity(
    questionId = requireString("questionId", path),
    tagId = requireString("tagId", path),
    confidence = double("confidence", path, 1.0),
    source = string("source", path),
)

private fun JsonValue.Obj.toMockPaper(path: String): MockPaperEntity = MockPaperEntity(
    id = requireString("id", path),
    title = string("title", path),
    courseName = string("courseName", path),
    questionIdsJson = string("questionIdsJson", path, "[]"),
    totalScore = double("totalScore", path),
    durationMinutes = int("durationMinutes", path),
    seed = long("seed", path),
    createdAt = long("createdAt", path),
)

private fun JsonValue.Obj.toMockAttempt(path: String): MockAttemptEntity = MockAttemptEntity(
    id = requireString("id", path),
    mockPaperId = string("mockPaperId", path),
    startedAt = long("startedAt", path),
    submittedAt = nullableLong("submittedAt", path),
    objectiveScore = double("objectiveScore", path),
    totalScore = double("totalScore", path),
    manualPending = int("manualPending", path),
)

private fun JsonValue.Obj.toMockAnswer(path: String): MockAnswerEntity = MockAnswerEntity(
    id = requireString("id", path),
    attemptId = string("attemptId", path),
    questionId = string("questionId", path),
    userAnswer = string("userAnswer", path),
    awardedScore = double("awardedScore", path),
    correct = nullableBool("correct", path),
    gradingMode = string("gradingMode", path, "EXACT"),
    answeredAt = long("answeredAt", path),
)

private fun JsonValue.Obj.toImportJob(path: String): ImportJobEntity = ImportJobEntity(
    id = requireString("id", path),
    fileName = string("fileName", path),
    sourcePath = string("sourcePath", path),
    fileHash = string("fileHash", path),
    parserVersion = string("parserVersion", path),
    status = string("status", path),
    paperId = nullableString("paperId", path),
    questionCount = int("questionCount", path),
    message = string("message", path),
    createdAt = long("createdAt", path),
    finishedAt = nullableLong("finishedAt", path),
)
