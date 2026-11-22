package com.poxiao.app.zhijing.domain.paper

/**
 * 真题覆盖分析。
 *
 * 统计口径：
 * - 考点覆盖按 **distinct 考点** 计数：一个考点只要有 ≥1 道题就算"已覆盖"；
 * - 掌握度来自 [TagCardLink] 的加权平均：
 *   mastery(tag) = Σ(link.weight × cardMastery) / Σ(link.weight)，
 *   其中 cardMastery 优先取调用方注入的 masteryByCard，其次取 link.mastery；
 * - 章节覆盖 = 章节内已覆盖考点数 / 章节考点总数；
 * - 年份/题型/分值覆盖按题目聚合，输出题量、分值与小分占比；
 * - 多标签题会在每个标签下各计一次分值，报告里明确保留这一事实。
 *
 * 纯函数、无副作用，可直接用于单测与 UI 层。
 */

data class TagCoverage(
    val tagId: String,
    val tagName: String,
    val chapter: String,
    /** 该考点下 distinct 题目数。 */
    val questionCount: Int,
    /** 该考点覆盖的试卷数。 */
    val paperCount: Int,
    val score: Double,
    /** 加权掌握度 0..1；无 TagCardLink 时为 0。 */
    val weightedMastery: Double,
    val hasCardLinks: Boolean,
    val covered: Boolean,
    val mastered: Boolean,
)

data class ChapterCoverage(
    val chapter: String,
    val tagCount: Int,
    val coveredTagCount: Int,
    val coverage: Double,
    val questionCount: Int,
    val score: Double,
    val weightedMastery: Double,
)

data class YearCoverage(
    val year: Int?,
    val paperCount: Int,
    val questionCount: Int,
    val distinctTags: Int,
    val coveredTags: Int,
    val score: Double,
)

data class TypeCoverage(
    val type: PaperQuestionType,
    val questionCount: Int,
    val score: Double,
    /** 题量占比 0..1。 */
    val share: Double,
)

data class CoverageReport(
    val courseName: String?,
    val totalQuestions: Int,
    val totalTags: Int,
    val coveredTags: Int,
    val masteredTags: Int,
    /** distinct 考点覆盖率。 */
    val tagCoverage: Double,
    /** 已覆盖考点中达到掌握阈值的比例。 */
    val masteryCoverage: Double,
    /** 全量考点按 TagCardLink 权重聚合的掌握度。 */
    val weightedMastery: Double,
    val totalScore: Double,
    val tags: List<TagCoverage>,
    val chapters: List<ChapterCoverage>,
    val years: List<YearCoverage>,
    val types: List<TypeCoverage>,
    /** 未掌握（含未覆盖）的考点，按掌握度升序。 */
    val weakTags: List<TagCoverage>,
)

class CoverageAnalyzer {

    fun analyze(
        papers: List<Paper>,
        questions: List<PaperQuestion>,
        tags: List<KnowledgeTag>,
        questionTags: List<QuestionTag>,
        cardLinks: List<TagCardLink> = emptyList(),
        masteryByCard: Map<String, Double> = emptyMap(),
        masteryThreshold: Double = 0.7,
        courseName: String? = null,
    ): CoverageReport {
        val filteredPapers = if (courseName == null) {
            papers
        } else {
            papers.filter { it.courseName == courseName }
        }
        val paperIds = filteredPapers.map { it.id }.toSet()
        val filteredQuestions = if (paperIds.isEmpty()) {
            if (courseName == null) questions else emptyList()
        } else {
            questions.filter { it.paperId in paperIds }
        }
        val questionIds = filteredQuestions.map { it.id }.toSet()
        val filteredTags = if (courseName == null) {
            tags
        } else {
            tags.filter { it.courseName == courseName || it.courseName.isBlank() }
        }
        val tagById = filteredTags.associateBy { it.id }
        val relevantQuestionTags = questionTags.filter {
            it.questionId in questionIds && it.tagId in tagById
        }

        val questionById = filteredQuestions.associateBy { it.id }
        val questionsByTag = LinkedHashMap<String, MutableSet<String>>()
        for (link in relevantQuestionTags) {
            questionsByTag.getOrPut(link.tagId) { linkedSetOf() }.add(link.questionId)
        }
        val paperByQuestion = filteredQuestions.associate { it.id to it.paperId }

        val masteryAggByTag = LinkedHashMap<String, MasteryAgg>()
        for (link in cardLinks) {
            if (link.tagId !in tagById) continue
            val mastery = (masteryByCard[link.cardId] ?: link.mastery ?: 0.0).coerceIn(0.0, 1.0)
            val aggregate = masteryAggByTag.getOrPut(link.tagId) { MasteryAgg() }
            aggregate.weighted += link.weight * mastery
            aggregate.weight += link.weight
        }

        val tagCoverages = filteredTags.map { tag ->
            val coveredQuestionIds = questionsByTag[tag.id].orEmpty()
            val tagQuestions = coveredQuestionIds.mapNotNull { questionById[it] }
            val aggregate = masteryAggByTag[tag.id]
            val weightedMastery = if (aggregate != null && aggregate.weight > 0.0) {
                (aggregate.weighted / aggregate.weight).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val hasLinks = aggregate != null && aggregate.weight > 0.0
            val covered = coveredQuestionIds.isNotEmpty()
            TagCoverage(
                tagId = tag.id,
                tagName = tag.name,
                chapter = tag.chapter,
                questionCount = coveredQuestionIds.size,
                paperCount = coveredQuestionIds.mapNotNull { paperByQuestion[it] }.toSet().size,
                score = tagQuestions.sumOf { it.score },
                weightedMastery = weightedMastery,
                hasCardLinks = hasLinks,
                covered = covered,
                mastered = covered && hasLinks && weightedMastery >= masteryThreshold,
            )
        }.sortedWith(compareBy<TagCoverage> { it.chapter }.thenBy { it.tagName }.thenBy { it.tagId })

        val coveredTags = tagCoverages.count { it.covered }
        val masteredTags = tagCoverages.count { it.mastered }
        val totalTagWeight = masteryAggByTag.values.sumOf { it.weight }
        val weightedMastery = if (totalTagWeight > 0.0) {
            (masteryAggByTag.values.sumOf { it.weighted } / totalTagWeight).coerceIn(0.0, 1.0)
        } else {
            0.0
        }

        val tagIdsByQuestion = relevantQuestionTags.groupBy { it.questionId }
            .mapValues { (_, links) -> links.map { it.tagId }.toSet() }

        val chapterGroups = filteredTags.groupBy { it.chapter }
        val chapterCoverages = chapterGroups.map { (chapter, chapterTags) ->
            val ids = chapterTags.map { it.id }.toSet()
            val chapterTagCoverage = tagCoverages.filter { it.tagId in ids }
            val chapterQuestionIds = relevantQuestionTags
                .asSequence()
                .filter { it.tagId in ids }
                .map { it.questionId }
                .toSet()
            val chapterScore = chapterQuestionIds.sumOf { questionById[it]?.score ?: 0.0 }
            val chapterWeighted = if (totalTagWeight > 0.0) {
                val relevant = chapterTags.mapNotNull { masteryAggByTag[it.id] }
                val weight = relevant.sumOf { it.weight }
                if (weight > 0.0) {
                    (relevant.sumOf { it.weighted } / weight).coerceIn(0.0, 1.0)
                } else {
                    0.0
                }
            } else {
                0.0
            }
            ChapterCoverage(
                chapter = chapter,
                tagCount = chapterTags.size,
                coveredTagCount = chapterTagCoverage.count { it.covered },
                coverage = ratio(chapterTagCoverage.count { it.covered }, chapterTags.size),
                questionCount = chapterQuestionIds.size,
                score = chapterScore,
                weightedMastery = chapterWeighted,
            )
        }.sortedBy { it.chapter }

        val yearGroups = filteredQuestions.groupBy { question ->
            filteredPapers.firstOrNull { it.id == question.paperId }?.year
        }
        val yearCoverages = yearGroups.map { (year, yearQuestions) ->
            val yearQuestionIds = yearQuestions.map { it.id }.toSet()
            val yearTagIds = yearQuestionIds.flatMap { tagIdsByQuestion[it].orEmpty() }.toSet()
            YearCoverage(
                year = year,
                paperCount = yearQuestions.map { it.paperId }.toSet().size,
                questionCount = yearQuestions.size,
                distinctTags = yearTagIds.size,
                coveredTags = yearTagIds.size,
                score = yearQuestions.sumOf { it.score },
            )
        }.sortedWith(compareBy<YearCoverage> { it.year == null }.thenBy { it.year ?: Int.MAX_VALUE })

        val typeCoverages = filteredQuestions.groupBy { it.type }
            .map { (type, typeQuestions) ->
                TypeCoverage(
                    type = type,
                    questionCount = typeQuestions.size,
                    score = typeQuestions.sumOf { it.score },
                    share = ratio(typeQuestions.size, filteredQuestions.size),
                )
            }
            .sortedBy { it.type.ordinal }

        return CoverageReport(
            courseName = courseName,
            totalQuestions = filteredQuestions.size,
            totalTags = tagCoverages.size,
            coveredTags = coveredTags,
            masteredTags = masteredTags,
            tagCoverage = ratio(coveredTags, tagCoverages.size),
            masteryCoverage = ratio(masteredTags, coveredTags),
            weightedMastery = weightedMastery,
            totalScore = filteredQuestions.sumOf { it.score },
            tags = tagCoverages,
            chapters = chapterCoverages,
            years = yearCoverages,
            types = typeCoverages,
            weakTags = tagCoverages.filter { !it.mastered }
                .sortedWith(compareBy<TagCoverage> { it.weightedMastery }.thenBy { it.questionCount }.thenBy { it.tagId }),
        )
    }

    private fun ratio(part: Int, total: Int): Double =
        if (total <= 0) 0.0 else part.toDouble() / total

    private class MasteryAgg {
        var weighted: Double = 0.0
        var weight: Double = 0.0
    }
}
