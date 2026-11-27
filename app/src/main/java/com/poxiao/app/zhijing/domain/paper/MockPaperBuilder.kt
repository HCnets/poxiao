package com.poxiao.app.zhijing.domain.paper

import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * 组卷与模拟判分。
 *
 * 组卷策略：
 * - 只在指定课程的试卷内选题，跳过 duplicateOf、REJECTED 与缺少答案的客观题；
 * - 题型配额按 [MockPaperRequest.typeWeights] 归一化分配，余数按小数部分从大到小补齐；
 * - 题目优先级 = 考点权重 × 2 + 薄弱度（1 - mastery）× 1.5 + verified 加成 + 稳定随机扰动；
 *   因此考点权重越高、掌握度越低，越容易被抽中；
 * - 分值：保留原卷分值；若指定 totalScore，则按比例缩放并修正尾差；
 * - 组卷顺序固定为 题型 → 试卷 → 题号，保证同 seed 同输入输出一致。
 *
 * 判分策略：
 * - CHOICE / MULTI_CHOICE：优先比较选项字母集合，其次比较选项文本；
 * - TRUE_FALSE：正确/错误、√/×、T/F 等写法归一；
 * - FILL：单空整体比较；多空按 `(1)(2)` / 分号 / 顿号 / 换行拆分后逐空比较；
 * - CALC / PROOF / SHORT：一律 MANUAL，correct = null，待人工给分。
 */

data class MockPaperRequest(
    val title: String,
    val courseName: String,
    val questionCount: Int = 20,
    val totalScore: Double? = null,
    val durationMinutes: Int = 120,
    val typeWeights: Map<PaperQuestionType, Double> = MockPaperBuilder.DEFAULT_TYPE_WEIGHTS,
    /** 考点权重：通常是真题出现频次或大纲重要度。 */
    val tagWeights: Map<String, Double> = emptyMap(),
    /** 考点掌握度 0..1；越低越优先。 */
    val masteryByTag: Map<String, Double> = emptyMap(),
    val seed: Long = MockPaperBuilder.DEFAULT_SEED,
    val includeNeedsReview: Boolean = true,
    /** 为 true 时忽略 [courseName] 的课程过滤，从传入的全部试卷抽题。 */
    val includeAllCourses: Boolean = false,
    /** 为 true 时在完成题型/试卷/题号排序后，按 seed 确定性打乱题目顺序。 */
    val shuffle: Boolean = false,
)

data class MockPaperResult(
    val mockPaper: MockPaper,
    val questions: List<PaperQuestion>,
    val warnings: List<String>,
    val typeCounts: Map<PaperQuestionType, Int>,
)

data class QuestionGrade(
    val questionId: String,
    val correct: Boolean?,
    val awardedScore: Double,
    val gradingMode: GradingMode,
    val manual: Boolean,
    val expected: String,
    val normalizedUserAnswer: String,
    val detail: String = "",
)

data class MockAttemptResult(
    val attempt: MockAttempt,
    val answers: List<MockAnswer>,
    val grades: List<QuestionGrade>,
    val manualQuestions: List<PaperQuestion>,
)

class MockPaperBuilder {

    fun build(
        request: MockPaperRequest,
        papers: List<Paper>,
        questions: List<PaperQuestion>,
        questionTags: List<QuestionTag> = emptyList(),
        tags: List<KnowledgeTag> = emptyList(),
    ): MockPaperResult {
        val warnings = mutableListOf<String>()
        val courseName = request.courseName.ifBlank { UNKNOWN_COURSE }
        val coursePapers = if (request.includeAllCourses) {
            papers
        } else {
            papers.filter { it.courseName == courseName }
        }
        val paperIds = coursePapers.map { it.id }.toSet()
        val scopedQuestions = if (paperIds.isEmpty()) {
            if (papers.isEmpty()) questions else emptyList()
        } else {
            questions.filter { it.paperId in paperIds }
        }

        val candidates = scopedQuestions.filter { question ->
            isEligible(question, request.includeNeedsReview)
        }
        if (candidates.isEmpty()) {
            warnings += "no_candidates"
        }

        val linksByQuestion = questionTags.groupBy { it.questionId }
        val byType = candidates.groupBy { it.type }
        val desired = request.questionCount.coerceAtLeast(0)
        val quotas = allocateCounts(
            desired = desired,
            weights = request.typeWeights,
            available = byType.mapValues { it.value.size },
        )

        val selected = mutableListOf<PaperQuestion>()
        val selectedIds = mutableSetOf<String>()
        for (type in PaperQuestionType.entries) {
            val quota = quotas[type] ?: 0
            if (quota <= 0) continue
            val pool = byType[type].orEmpty()
                .sortedWith(
                    compareByDescending<PaperQuestion> { priority(it, linksByQuestion, request) }
                        .thenBy { it.id },
                )
            for (question in pool) {
                if (selected.size >= desired) break
                if (countOfType(selected, type) >= quota) break
                if (selectedIds.add(question.id)) selected += question
            }
        }

        if (selected.size < desired) {
            val remaining = candidates
                .filter { it.id !in selectedIds }
                .sortedWith(
                    compareByDescending<PaperQuestion> { priority(it, linksByQuestion, request) }
                        .thenBy { it.id },
                )
            for (question in remaining) {
                if (selected.size >= desired) break
                if (selectedIds.add(question.id)) selected += question
            }
        }

        if (selected.size < desired) {
            warnings += "insufficient_questions:${selected.size}/$desired"
        }

        val ordered = selected.sortedWith(
            compareBy<PaperQuestion> { it.type.ordinal }
                .thenBy { it.paperId }
                .thenBy { it.number },
        )
        val scored = applyScores(ordered, request.totalScore)
        val finalQuestions = if (request.shuffle) {
            scored.shuffled(java.util.Random(request.seed))
        } else {
            scored
        }
        val totalScore = finalQuestions.sumOf { it.score }
        val duration = request.durationMinutes.coerceIn(5, 600)
        if (duration != request.durationMinutes) warnings += "duration_clamped"
        if (request.totalScore != null && request.totalScore <= 0.0) warnings += "invalid_total_score"

        val mockPaper = MockPaper(
            id = mockPaperId(courseName, request.title, request.seed),
            title = request.title.ifBlank { "模拟卷" },
            courseName = courseName,
            questionIds = finalQuestions.map { it.id },
            totalScore = totalScore,
            durationMinutes = duration,
            seed = request.seed,
            createdAt = System.currentTimeMillis(),
        )
        val typeCounts = LinkedHashMap<PaperQuestionType, Int>()
        for (type in PaperQuestionType.entries) {
            val count = finalQuestions.count { it.type == type }
            if (count > 0) typeCounts[type] = count
        }
        return MockPaperResult(
            mockPaper = mockPaper,
            questions = finalQuestions,
            warnings = warnings,
            typeCounts = typeCounts,
        )
    }

    // ---------------------------------------------------------------------
    // 判分
    // ---------------------------------------------------------------------

    fun gradeAnswer(question: PaperQuestion, userAnswer: String): QuestionGrade {
        val trimmedUser = userAnswer.trim()
        if (question.gradingMode == GradingMode.MANUAL || question.type.requiresManualGrading) {
            return QuestionGrade(
                questionId = question.id,
                correct = null,
                awardedScore = 0.0,
                gradingMode = GradingMode.MANUAL,
                manual = true,
                expected = question.answer,
                normalizedUserAnswer = trimmedUser,
                detail = "主观题待人工判分",
            )
        }
        val correct = isObjectiveCorrect(question, trimmedUser)
        return QuestionGrade(
            questionId = question.id,
            correct = correct,
            awardedScore = if (correct) question.score else 0.0,
            gradingMode = GradingMode.AUTO,
            manual = false,
            expected = question.answer,
            normalizedUserAnswer = trimmedUser,
            detail = if (correct) "正确" else "错误",
        )
    }

    fun gradeAttempt(
        mockPaper: MockPaper,
        questions: List<PaperQuestion>,
        userAnswers: Map<String, String>,
        attemptId: String = "attempt_${mockPaper.id}",
        now: Long = System.currentTimeMillis(),
    ): MockAttemptResult {
        val order = mockPaper.questionIds.withIndex().associate { (index, id) -> id to index }
        val ordered = questions
            .filter { it.id in order }
            .sortedBy { order[it.id] ?: Int.MAX_VALUE }
        val grades = ordered.map { question ->
            gradeAnswer(question, userAnswers[question.id].orEmpty())
        }
        val answers = ordered.mapIndexed { index, question ->
            val grade = grades[index]
            MockAnswer(
                id = "ma_${attemptId}_${question.id}",
                attemptId = attemptId,
                questionId = question.id,
                userAnswer = userAnswers[question.id].orEmpty(),
                awardedScore = grade.awardedScore,
                correct = grade.correct,
                gradingMode = grade.gradingMode,
                answeredAt = now,
            )
        }
        val objectiveScore = grades.filter { !it.manual }.sumOf { it.awardedScore }
        val manualQuestions = ordered.filterIndexed { index, _ -> grades[index].manual }
        val attempt = MockAttempt(
            id = attemptId,
            mockPaperId = mockPaper.id,
            startedAt = now,
            submittedAt = now,
            objectiveScore = objectiveScore,
            totalScore = objectiveScore,
            manualPending = manualQuestions.size,
        )
        return MockAttemptResult(
            attempt = attempt,
            answers = answers,
            grades = grades,
            manualQuestions = manualQuestions,
        )
    }

    fun isObjectiveCorrect(question: PaperQuestion, userAnswer: String): Boolean {
        if (!question.type.isObjective) return false
        val user = userAnswer.trim()
        if (user.isEmpty()) return false
        return when (question.type) {
            PaperQuestionType.CHOICE -> matchChoice(question, user)
            PaperQuestionType.MULTI_CHOICE -> matchMultiChoice(question, user)
            PaperQuestionType.TRUE_FALSE -> matchTrueFalse(question, user)
            PaperQuestionType.FILL -> matchFill(question, user)
            else -> false
        }
    }

    private fun matchChoice(question: PaperQuestion, user: String): Boolean {
        val expectedLetters = lettersOf(question.answer)
        val userLetters = lettersOf(user)
        if (expectedLetters.isNotEmpty()) {
            if (userLetters.isNotEmpty()) return expectedLetters == userLetters
            val expectedOption = question.options.getOrNull(expectedLetters.first() - 'A')
            if (expectedOption != null) {
                if (normalizeComparable(expectedOption) == normalizeComparable(user)) return true
            }
        }
        return matchesAnyAccepted(question, user)
    }

    private fun matchMultiChoice(question: PaperQuestion, user: String): Boolean {
        val expectedLetters = lettersOf(question.answer)
        val userLetters = lettersOf(user)
        if (expectedLetters.isNotEmpty() && userLetters.isNotEmpty()) {
            return expectedLetters == userLetters
        }
        return matchesAnyAccepted(question, user)
    }

    private fun matchTrueFalse(question: PaperQuestion, user: String): Boolean {
        val expected = normalizeTrueFalse(question.answer)
        val actual = normalizeTrueFalse(user)
        if (expected != null && actual != null) return expected == actual
        return matchesAnyAccepted(question, user)
    }

    private fun matchFill(question: PaperQuestion, user: String): Boolean {
        if (question.blankCount <= 1) {
            return matchesAnyAccepted(question, user)
        }
        val expected = expectedBlanks(question)
        val actual = splitBlanks(user, question.blankCount)
        if (actual.size < question.blankCount) return false
        for (index in 0 until question.blankCount) {
            val expectedValue = normalizeComparable(expected.getOrElse(index) { "" })
            val actualValue = normalizeComparable(actual.getOrElse(index) { "" })
            if (expectedValue.isEmpty() || actualValue.isEmpty()) return false
            if (expectedValue != actualValue) return false
        }
        return true
    }

    private fun matchesAnyAccepted(question: PaperQuestion, user: String): Boolean {
        val normalizedUser = normalizeComparable(user)
        if (normalizedUser.isEmpty()) return false
        val accepted = (question.acceptedAnswers + question.answer)
            .map { normalizeComparable(it) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (normalizedUser in accepted) return true
        if (question.type == PaperQuestionType.CHOICE || question.type == PaperQuestionType.MULTI_CHOICE) {
            val userLetters = lettersOf(user)
            if (userLetters.isNotEmpty()) {
                val expectedLetters = lettersOf(question.answer)
                if (expectedLetters.isNotEmpty() && userLetters == expectedLetters) return true
            }
        }
        return false
    }

    private fun expectedBlanks(question: PaperQuestion): List<String> {
        if (question.acceptedAnswers.size == question.blankCount) {
            return question.acceptedAnswers
        }
        val parts = splitBlanks(question.answer, question.blankCount)
        return (0 until question.blankCount).map { parts.getOrElse(it) { "" } }
    }

    private fun splitBlanks(raw: String, count: Int): List<String> {
        if (count <= 1) return listOf(raw.trim())
        val marked = NUMBERED_MARK.replace(raw, MARK)
        if (marked.contains(MARK)) {
            val parts = marked.split(MARK).map { it.trim().trim('；', ';', '，', ',', '、', '|') }
                .filter { it.isNotEmpty() }
            if (parts.isNotEmpty()) return parts
        }
        val lines = raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size >= 2) return lines
        val separated = raw.split(SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }
        if (separated.size >= 2) return separated
        return listOf(raw.trim())
    }

    private fun lettersOf(raw: String): List<Char> {
        val text = raw.trim()
        if (!LETTER_ANSWER.matches(text)) return emptyList()
        return text.filter { it.isLetter() }
            .map { it.uppercaseChar() }
            .distinct()
            .sorted()
    }

    private fun normalizeComparable(text: String): String =
        text.lowercase().replace(NOISE, "")

    private fun normalizeTrueFalse(raw: String): String? {
        val text = normalizeComparable(raw)
        return when {
            text in TRUE_SET -> "正确"
            text in FALSE_SET -> "错误"
            else -> null
        }
    }

    // ---------------------------------------------------------------------
    // 配额 / 优先级 / 分值
    // ---------------------------------------------------------------------

    private fun allocateCounts(
        desired: Int,
        weights: Map<PaperQuestionType, Double>,
        available: Map<PaperQuestionType, Int>,
    ): Map<PaperQuestionType, Int> {
        if (desired <= 0) return emptyMap()
        val active = weights.filter { (type, weight) ->
            weight > 0.0 && (available[type] ?: 0) > 0
        }.toMutableMap()
        if (active.isEmpty()) return emptyMap()
        val totalWeight = active.values.sum()
        if (totalWeight <= 0.0) return emptyMap()

        val exact = active.mapValues { (_, weight) -> desired * weight / totalWeight }
        val result = LinkedHashMap<PaperQuestionType, Int>()
        for (type in PaperQuestionType.entries) {
            val value = exact[type] ?: continue
            result[type] = minOf(floor(value).toInt(), available[type] ?: 0)
        }
        var assigned = result.values.sum()
        val order = exact.entries.sortedWith(
            compareByDescending<Map.Entry<PaperQuestionType, Double>> { it.value - floor(it.value) }
                .thenBy { it.key.ordinal },
        )

        var progressed = true
        while (assigned < desired && progressed) {
            progressed = false
            for (entry in order) {
                if (assigned >= desired) break
                val type = entry.key
                val currentCount = result[type] ?: 0
                val capacity = available[type] ?: 0
                if (currentCount < capacity) {
                    result[type] = currentCount + 1
                    assigned++
                    progressed = true
                }
            }
        }
        return result
    }

    private fun priority(
        question: PaperQuestion,
        linksByQuestion: Map<String, List<QuestionTag>>,
        request: MockPaperRequest,
    ): Double {
        val links = linksByQuestion[question.id].orEmpty()
        val tagWeight = if (links.isEmpty()) {
            DEFAULT_TAG_WEIGHT
        } else {
            links.maxOfOrNull { link ->
                (request.tagWeights[link.tagId] ?: DEFAULT_TAG_WEIGHT) * link.confidence
            } ?: DEFAULT_TAG_WEIGHT
        }
        val mastery = if (links.isEmpty()) {
            0.5
        } else {
            links.map { link -> (request.masteryByTag[link.tagId] ?: 0.5).coerceIn(0.0, 1.0) }.average()
        }
        val gap = (1.0 - mastery).coerceIn(0.0, 1.0)
        val verifiedBonus = if (question.verified) 0.3 else 0.0
        val scoreBonus = if (question.score > 0.0) 0.1 else 0.0
        val jitter = stableUnit("${request.seed}:${question.id}") * 0.5
        return tagWeight * 2.0 + gap * 1.5 + verifiedBonus + scoreBonus + jitter
    }

    private fun applyScores(
        questions: List<PaperQuestion>,
        requestedTotal: Double?,
    ): List<PaperQuestion> {
        if (questions.isEmpty()) return questions
        val originalTotal = questions.sumOf { it.score }
        val target = when {
            requestedTotal != null && requestedTotal > 0.0 -> requestedTotal
            originalTotal > 0.0 -> originalTotal
            else -> questions.size * DEFAULT_SCORE_PER_QUESTION
        }
        val scaled = if (originalTotal > 0.0) {
            questions.map { question ->
                question.copy(score = round2(question.score * target / originalTotal))
            }
        } else {
            val each = round2(target / questions.size)
            questions.map { it.copy(score = each) }
        }
        val diff = round2(target - scaled.sumOf { it.score })
        if (abs(diff) >= 0.005) {
            val last = scaled.last()
            return scaled.dropLast(1) + last.copy(score = round2(last.score + diff))
        }
        return scaled
    }

    private fun countOfType(questions: List<PaperQuestion>, type: PaperQuestionType): Int =
        questions.count { it.type == type }

    private fun isEligible(question: PaperQuestion, includeNeedsReview: Boolean): Boolean {
        if (question.duplicateOf != null) return false
        if (question.reviewStatus == ReviewStatus.REJECTED) return false
        if (!includeNeedsReview && question.reviewStatus == ReviewStatus.NEEDS_REVIEW) return false
        if (!question.type.requiresManualGrading && !question.hasUsableAnswer) return false
        return true
    }

    private fun mockPaperId(courseName: String, title: String, seed: Long): String {
        val raw = "$courseName|$title|$seed"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(16)
        for (index in 0 until 8) {
            builder.append(HEX[(digest[index].toInt() ushr 4) and 0x0F])
            builder.append(HEX[digest[index].toInt() and 0x0F])
        }
        return "mock_$builder"
    }

    private fun stableUnit(key: String): Double {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        var value = 0L
        for (index in 0 until 8) {
            value = (value shl 8) or (digest[index].toLong() and 0xFF)
        }
        return (value ushr 1).toDouble() / Long.MAX_VALUE.toDouble()
    }

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    companion object {
        const val DEFAULT_SEED: Long = 20261121L
        private const val DEFAULT_TAG_WEIGHT = 0.5
        private const val DEFAULT_SCORE_PER_QUESTION = 5.0
        private const val UNKNOWN_COURSE = "未分类"
        private const val MARK = "\u0001"
        private val HEX = "0123456789abcdef".toCharArray()

        val DEFAULT_TYPE_WEIGHTS: Map<PaperQuestionType, Double> = mapOf(
            PaperQuestionType.CHOICE to 4.0,
            PaperQuestionType.MULTI_CHOICE to 1.0,
            PaperQuestionType.TRUE_FALSE to 1.0,
            PaperQuestionType.FILL to 2.0,
            PaperQuestionType.CALC to 2.0,
            PaperQuestionType.PROOF to 1.0,
            PaperQuestionType.SHORT to 1.0,
        )

        private val LETTER_ANSWER = Regex("^[A-Ha-h](?:[\\s,，、/]*[A-Ha-h])*$")
        private val NUMBERED_MARK = Regex("[（(]\\s*\\d+\\s*[)）]")
        private val SEPARATORS = Regex("[；;、|]")
        private val NOISE = Regex("[\\s\\p{P}\\p{S}]+")
        private val TRUE_SET = setOf("正确", "对", "√", "✓", "t", "true", "是", "y", "yes")
        private val FALSE_SET = setOf("错误", "错", "×", "✗", "x", "f", "false", "否", "n", "no")
    }
}
