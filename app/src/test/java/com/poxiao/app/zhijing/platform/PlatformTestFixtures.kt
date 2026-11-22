package com.poxiao.app.zhijing.platform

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
import com.poxiao.app.zhijing.platform.backup.PlanOverrideBackup
import com.poxiao.app.zhijing.platform.backup.ZhijingBackupDataSource
import com.poxiao.app.zhijing.platform.backup.ZhijingBackupSnapshot
import java.time.LocalDate

/** 测试夹具：19 张表各放少量行，所有真题库外键闭合。 */
object PlatformTestFixtures {

    const val NOW: Long = 1_800_000_000_000L
    val TODAY: LocalDate = LocalDate.of(2026, 11, 21)

    fun fullSnapshot(): ZhijingBackupSnapshot = ZhijingBackupSnapshot(
        targets = listOf(
            ExamTargetEntity(
                id = "target-1",
                title = "数据结构期末",
                courseName = "数据结构",
                examDateEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
                dailyMinutes = 60,
                sourceEventId = "event-1",
                createdAt = NOW - 10_000,
            ),
        ),
        examPoints = listOf(
            ExamPointEntity(
                id = "point-1",
                examTargetId = "target-1",
                year = 2025,
                courseName = "数据结构",
                cardId = "card-1",
                weight = 1.5,
                sourceType = "PUBLIC",
                sourceRef = "2025 期末真题",
            ),
            ExamPointEntity(
                id = "point-2",
                examTargetId = "target-1",
                year = 2024,
                courseName = "数据结构",
                cardId = "card-2",
                weight = 1.0,
                sourceType = "SELF_BUILT",
                sourceRef = "",
            ),
        ),
        cards = listOf(
            KnowledgeCardEntity(
                id = "card-1",
                noteId = "note-1",
                courseName = "数据结构",
                chapter = "树",
                title = "二叉搜索树",
                summary = "左小右大，中序遍历有序",
                sourceExcerpt = "二叉搜索树的中序遍历是升序序列。",
                sourceStart = 0,
                sourceEnd = 18,
                importance = 3,
                difficulty = 3,
                tagsJson = "[\"树\",\"搜索\"]",
                createdAt = NOW - 9_000,
            ),
            KnowledgeCardEntity(
                id = "card-2",
                noteId = "note-1",
                courseName = "数据结构",
                chapter = null,
                title = "堆",
                summary = "完全二叉树，父节点不大于子节点",
                sourceExcerpt = "小根堆的父节点不大于子节点。",
                sourceStart = 19,
                sourceEnd = 35,
                importance = 2,
                difficulty = 2,
                tagsJson = "[\"堆\"]",
                createdAt = NOW - 8_000,
            ),
        ),
        questions = listOf(
            QuestionEntity(
                id = "question-1",
                cardId = "card-1",
                type = "CLOZE",
                stem = "二叉搜索树的____遍历是升序。",
                answer = "中序",
                optionsJson = "[]",
                explanation = "左根右。",
                sourceExcerpt = "二叉搜索树的中序遍历是升序序列。",
                difficulty = 2,
                verified = true,
                generator = "rule-v1",
                createdAt = NOW - 7_000,
            ),
            QuestionEntity(
                id = "question-2",
                cardId = "card-2",
                type = "SINGLE_CHOICE",
                stem = "小根堆的根节点是什么？",
                answer = "最小值",
                optionsJson = "[\"最小值\",\"最大值\"]",
                explanation = "小根堆根最小。",
                sourceExcerpt = "小根堆的父节点不大于子节点。",
                difficulty = 2,
                verified = true,
                generator = "rule-v1",
                createdAt = NOW - 6_000,
            ),
        ),
        memoryStates = listOf(
            MemoryStateEntity(
                cardId = "card-1",
                stability = 3.5,
                difficulty = 4.2,
                dueAt = NOW + 86_400_000,
                lastReviewAt = NOW - 86_400_000,
                reps = 4,
                lapses = 1,
                mastery = 0.62,
                updatedAt = NOW - 86_400_000,
            ),
            MemoryStateEntity(
                cardId = "card-2",
                stability = 1.2,
                difficulty = 6.0,
                dueAt = NOW - 1_000,
                lastReviewAt = null,
                reps = 0,
                lapses = 0,
                mastery = 0.0,
                updatedAt = NOW - 5_000,
            ),
        ),
        answers = listOf(
            AnswerRecordEntity(
                id = "answer-1",
                questionId = "question-1",
                cardId = "card-1",
                grade = 3,
                correct = true,
                latencyMs = 8_500,
                answeredAt = NOW - 86_400_000,
            ),
            AnswerRecordEntity(
                id = "answer-2",
                questionId = "question-2",
                cardId = "card-2",
                grade = 1,
                correct = false,
                latencyMs = 12_000,
                answeredAt = NOW - 3_600_000,
            ),
        ),
        planItems = listOf(
            PlanItemEntity(
                id = "legacy-plan-1",
                planDateEpochDay = TODAY.toEpochDay(),
                cardId = "card-1",
                questionId = "question-1",
                kind = "REVIEW",
                minutes = 5,
                priority = 2.4,
                reason = "到期复习",
                status = "PENDING",
            ),
            PlanItemEntity(
                id = "legacy-plan-2",
                planDateEpochDay = TODAY.plusDays(1).toEpochDay(),
                cardId = "card-2",
                questionId = null,
                kind = "PRACTICE",
                minutes = 6,
                priority = 1.2,
                reason = "新卡练习",
                status = "DONE",
            ),
        ),
        reviewLogs = listOf(
            ReviewLogEntity(
                id = "log-1",
                cardId = "card-1",
                rating = 3,
                stateBefore = "new",
                stabilityBefore = 0.0,
                difficultyBefore = 5.0,
                elapsedDays = 0.0,
                scheduledDays = 3,
                stateAfter = "review",
                stabilityAfter = 3.5,
                difficultyAfter = 4.2,
                schedulerVersion = "fsrs6-v1",
                reviewedAt = NOW - 86_400_000,
                latencyMs = 8_500,
                sameDay = false,
            ),
            ReviewLogEntity(
                id = "log-2",
                cardId = "card-2",
                rating = 1,
                stateBefore = "review",
                stabilityBefore = 2.0,
                difficultyBefore = 5.0,
                elapsedDays = 2.0,
                scheduledDays = 1,
                stateAfter = "relearning",
                stabilityAfter = 1.2,
                difficultyAfter = 6.0,
                schedulerVersion = "fsrs6-v1",
                reviewedAt = NOW - 3_600_000,
                latencyMs = 12_000,
                sameDay = true,
            ),
        ),
        planV2 = listOf(
            PlanItemV2Entity(
                id = "plan-target-1-card-1",
                targetId = "target-1",
                sourceId = "card-1",
                planDateEpochDay = TODAY.toEpochDay(),
                startMinute = 8 * 60,
                endMinute = 8 * 60 + 5,
                locked = false,
                sourceType = "AUTO",
                originDateEpochDay = TODAY.toEpochDay(),
                sortKey = 0,
                courseName = "数据结构",
                kind = "REVIEW",
                status = "PENDING",
                reason = "到期复习",
                priority = 2.4,
            ),
            PlanItemV2Entity(
                id = "plan-target-1-card-2",
                targetId = "target-1",
                sourceId = "card-2",
                planDateEpochDay = TODAY.plusDays(1).toEpochDay(),
                startMinute = 9 * 60,
                endMinute = 9 * 60 + 6,
                locked = true,
                sourceType = "MANUAL",
                originDateEpochDay = TODAY.toEpochDay(),
                sortKey = 1,
                courseName = "数据结构",
                kind = "PRACTICE",
                status = "DONE",
                reason = "用户锁定",
                priority = 1.2,
            ),
        ),
        planOverrides = listOf(
            PlanOverrideBackup(
                targetId = "target-1",
                sourceId = "card-1",
                fromDateEpochDay = TODAY.toEpochDay(),
                toDateEpochDay = TODAY.plusDays(1).toEpochDay(),
                fromStartMinute = 8 * 60,
                toStartMinute = 10 * 60,
                sequence = 1,
                undoneAt = null,
            ),
            PlanOverrideBackup(
                targetId = "target-1",
                sourceId = "card-2",
                fromDateEpochDay = TODAY.toEpochDay(),
                toDateEpochDay = TODAY.toEpochDay(),
                fromStartMinute = 9 * 60,
                toStartMinute = 11 * 60,
                sequence = 2,
                undoneAt = NOW,
            ),
        ),
        papers = listOf(
            PaperEntity(
                id = "paper-1",
                title = "2025 数据结构期末真题",
                courseName = "数据结构",
                year = 2025,
                examType = "FINAL",
                sourceType = "PUBLIC",
                license = "CC-BY",
                sourceUrl = "https://example.com/paper",
                fileHash = "hash-1",
                parseStatus = "PARSED",
                parseError = null,
                parserVersion = "md-v1",
                assetPath = "papers/paper-1.md",
                createdAt = NOW - 100_000,
                updatedAt = NOW - 90_000,
            ),
        ),
        paperQuestions = listOf(
            PaperQuestionEntity(
                id = "paper-question-1",
                paperId = "paper-1",
                number = 1,
                originalNumber = 1,
                type = "SINGLE_CHOICE",
                stem = "中序遍历二叉搜索树得到什么序列？",
                optionsJson = "[\"升序\",\"降序\"]",
                answer = "A",
                acceptedAnswersJson = "[\"A\"]",
                blankCount = 0,
                explanation = "左根右。",
                score = 5.0,
                section = "选择题",
                reviewStatus = "APPROVED",
                gradingMode = "EXACT",
                parseWarningsJson = "[]",
                cardId = "card-1",
                page = 1,
                bboxJson = null,
                verified = true,
                duplicateOf = null,
                difficulty = 2,
                createdAt = NOW - 80_000,
            ),
            PaperQuestionEntity(
                id = "paper-question-2",
                paperId = "paper-1",
                number = 2,
                originalNumber = 2,
                type = "TRUE_FALSE",
                stem = "小根堆的根节点是最小值。",
                optionsJson = "[\"正确\",\"错误\"]",
                answer = "正确",
                acceptedAnswersJson = "[\"正确\",\"T\"]",
                blankCount = 0,
                explanation = "定义如此。",
                score = 3.0,
                section = "判断题",
                reviewStatus = "APPROVED",
                gradingMode = "EXACT",
                parseWarningsJson = "[]",
                cardId = "card-2",
                page = 2,
                bboxJson = "[1,2,3,4]",
                verified = true,
                duplicateOf = null,
                difficulty = 1,
                createdAt = NOW - 70_000,
            ),
        ),
        paperTags = listOf(
            KnowledgeTagEntity(
                id = "tag-1",
                courseName = "数据结构",
                chapter = "树",
                name = "二叉搜索树",
                aliasesJson = "[\"BST\"]",
                weight = 1.5,
                syllabusRef = "3.2",
                createdAt = NOW - 60_000,
            ),
            KnowledgeTagEntity(
                id = "tag-2",
                courseName = "数据结构",
                chapter = "堆",
                name = "小根堆",
                aliasesJson = "[]",
                weight = 1.0,
                syllabusRef = "4.1",
                createdAt = NOW - 50_000,
            ),
        ),
        paperTagCards = listOf(
            TagCardLinkEntity(tagId = "tag-1", cardId = "card-1", weight = 1.0, mastery = 0.62),
            TagCardLinkEntity(tagId = "tag-2", cardId = "card-2", weight = 0.8, mastery = null),
        ),
        paperQuestionTags = listOf(
            QuestionTagEntity(questionId = "paper-question-1", tagId = "tag-1", confidence = 0.95, source = "MANUAL"),
            QuestionTagEntity(questionId = "paper-question-2", tagId = "tag-2", confidence = 0.80, source = "RULE"),
        ),
        mockPapers = listOf(
            MockPaperEntity(
                id = "mock-paper-1",
                title = "数据结构模拟卷 A",
                courseName = "数据结构",
                questionIdsJson = "[\"paper-question-1\",\"paper-question-2\"]",
                totalScore = 8.0,
                durationMinutes = 30,
                seed = 42,
                createdAt = NOW - 40_000,
            ),
        ),
        mockAttempts = listOf(
            MockAttemptEntity(
                id = "mock-attempt-1",
                mockPaperId = "mock-paper-1",
                startedAt = NOW - 30_000,
                submittedAt = NOW - 20_000,
                objectiveScore = 8.0,
                totalScore = 8.0,
                manualPending = 0,
            ),
        ),
        mockAnswers = listOf(
            MockAnswerEntity(
                id = "mock-answer-1",
                attemptId = "mock-attempt-1",
                questionId = "paper-question-1",
                userAnswer = "A",
                awardedScore = 5.0,
                correct = true,
                gradingMode = "EXACT",
                answeredAt = NOW - 25_000,
            ),
            MockAnswerEntity(
                id = "mock-answer-2",
                attemptId = "mock-attempt-1",
                questionId = "paper-question-2",
                userAnswer = "错误",
                awardedScore = 0.0,
                correct = false,
                gradingMode = "EXACT",
                answeredAt = NOW - 24_000,
            ),
        ),
        importJobs = listOf(
            ImportJobEntity(
                id = "import-1",
                fileName = "paper.md",
                sourcePath = "/downloads/paper.md",
                fileHash = "hash-1",
                parserVersion = "md-v1",
                status = "SUCCEEDED",
                paperId = "paper-1",
                questionCount = 2,
                message = "导入完成",
                createdAt = NOW - 110_000,
                finishedAt = NOW - 100_000,
            ),
        ),
    )
}

/** 纯内存数据源：模拟事务的“要么全换、要么不动”。 */
class InMemoryZhijingBackupDataSource(
    initial: ZhijingBackupSnapshot = ZhijingBackupSnapshot(),
    val mainAppNotes: MutableList<String> = mutableListOf("note-1", "note-2"),
) : ZhijingBackupDataSource {

    var current: ZhijingBackupSnapshot = initial
        private set

    var replaceCalls: Int = 0
        private set
    var clearCalls: Int = 0
        private set
    var failNextReplace: Boolean = false

    override suspend fun snapshot(): ZhijingBackupSnapshot = current

    override suspend fun replaceAll(snapshot: ZhijingBackupSnapshot) {
        replaceCalls++
        if (failNextReplace) {
            failNextReplace = false
            throw IllegalStateException("模拟数据库约束失败")
        }
        // 模拟事务提交：只有成功才替换内存状态。
        current = snapshot
    }

    override suspend fun clearAll() {
        clearCalls++
        current = ZhijingBackupSnapshot()
    }
}
