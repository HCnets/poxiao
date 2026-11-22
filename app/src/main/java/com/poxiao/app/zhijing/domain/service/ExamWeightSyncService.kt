package com.poxiao.app.zhijing.domain.service

import com.poxiao.app.zhijing.domain.model.ExamPoint
import com.poxiao.app.zhijing.domain.model.SourceType
import com.poxiao.app.zhijing.domain.paper.PaperRepository
import com.poxiao.app.zhijing.domain.repo.ZhijingRepository
import java.time.LocalDate

/**
 * 把已导入真题的考点频次折算为考试目标的卡片权重。
 *
 * 规则全部本地、可解释：
 * - 同一考点在真题里出现的次数越多，权重越高；
 * - 卡片标题/摘要命中考点名或别名，才建立关联；
 * - 权重封顶 3.0，避免单卡吃掉整天的计划。
 *
 * 不保存题面与答案，只写 ExamPoint（年份、课程、卡、权重、来源）。
 */
class ExamWeightSyncService(
    private val zhijingRepo: ZhijingRepository,
    private val paperRepo: PaperRepository,
) {

    suspend fun syncAll(): Int {
        val targets = zhijingRepo.examTargets()
        if (targets.isEmpty()) return 0
        return targets.sumOf { target -> syncCourse(target.courseName) }
    }

    suspend fun syncCourse(courseName: String): Int {
        val targets = zhijingRepo.examTargets().filter { it.courseName == courseName }
        if (targets.isEmpty()) return 0
        val papers = paperRepo.papers(courseName)
        if (papers.isEmpty()) return 0
        val tags = paperRepo.tags(courseName).ifEmpty { paperRepo.tags(null) }
        if (tags.isEmpty()) return 0

        val tagFrequency = mutableMapOf<String, Int>()
        for (paper in papers) {
            for (question in paperRepo.questionsForPaper(paper.id)) {
                for (link in paperRepo.questionTags(question.id)) {
                    tagFrequency.merge(link.tagId, 1, Int::plus)
                }
            }
        }
        if (tagFrequency.isEmpty()) return 0

        val allCards = zhijingRepo.allCards()
        val courseCards = allCards.filter { it.courseName == courseName }.ifEmpty { allCards }
        if (courseCards.isEmpty()) return 0

        val year = papers.mapNotNull { it.year }.firstOrNull() ?: LocalDate.now().year
        var written = 0
        for (target in targets) {
            val points = courseCards.mapNotNull { card ->
                val matched = tags.filter { tag -> matches(card.title, card.summary, tag.name, tag.aliases) }
                val frequency = matched.sumOf { tagFrequency[it.id] ?: 0 }
                if (frequency <= 0) return@mapNotNull null
                ExamPoint(
                    id = "ep_${target.id}_${card.id}",
                    examTargetId = target.id,
                    year = year,
                    courseName = courseName,
                    cardId = card.id,
                    weight = (1.0 + frequency * 0.15).coerceIn(1.0, 3.0),
                    sourceType = SourceType.SELF_BUILT,
                    sourceRef = papers.joinToString(",") { it.id },
                )
            }
            if (points.isNotEmpty()) {
                zhijingRepo.upsertExamPoints(points)
                written += points.size
            }
        }
        return written
    }

    private fun matches(
        cardTitle: String,
        cardSummary: String,
        tagName: String,
        aliases: List<String>,
    ): Boolean {
        val haystack = "$cardTitle $cardSummary".lowercase()
        val keys = (listOf(tagName) + aliases)
            .map { it.trim().lowercase() }
            .filter { it.length >= 2 }
        return keys.any { key -> haystack.contains(key) || cardTitle.lowercase().contains(key) }
    }
}
