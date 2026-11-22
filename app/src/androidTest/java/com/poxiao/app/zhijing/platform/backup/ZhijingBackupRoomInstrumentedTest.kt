package com.poxiao.app.zhijing.platform.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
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
import com.poxiao.app.zhijing.data.local.entity.PlanOverrideEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionTagEntity
import com.poxiao.app.zhijing.data.local.entity.ReviewLogEntity
import com.poxiao.app.zhijing.data.local.entity.TagCardLinkEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 真实 Room 数据库上的备份/恢复仪器测试（in-memory）。
 *
 * 验证：
 * - 19 张表 seed 后能完整导出；
 * - `deleteAll()` 清空；
 * - `restore()` 后快照逐表相等；
 * - 损坏 JSON / 重复 ID 在事务前被拒绝，库内数据不被清空；
 * - 恢复走 `RoomDatabase.withTransaction`（由生产数据源实现）。
 *
 * 前置依赖与运行命令同 [com.poxiao.app.zhijing.platform.migration.ZhijingMigrationInstrumentedTest]。
 */
@RunWith(AndroidJUnit4::class)
class ZhijingBackupRoomInstrumentedTest {

    private lateinit var context: Context
    private lateinit var database: ZhijingDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ZhijingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun backupRestoreRoundTripAcrossAllTables() = runBlocking {
        seedAllTables()
        val dataSource = RoomZhijingBackupDataSource(database)
        val service = ZhijingBackupService(dataSource, clock = { NOW }, appVersion = "test")

        val before = dataSource.snapshot()
        assertEquals(19, before.counts.total)
        assertTrue(before.counts.cards == 1)
        assertTrue(before.counts.papers == 1)

        val json = service.exportJson()
        val deleteReport = service.deleteAll()
        assertEquals(before.counts.total, deleteReport.deletedRows)
        assertTrue(dataSource.snapshot().isEmpty())

        val restoreReport = service.restore(json)
        assertEquals(before.counts, restoreReport.counts)
        assertEquals(before, dataSource.snapshot())
    }

    @Test
    fun corruptedAndDuplicateBackupsDoNotWipeExistingData() = runBlocking {
        seedAllTables()
        val dataSource = RoomZhijingBackupDataSource(database)
        val service = ZhijingBackupService(dataSource, clock = { NOW }, appVersion = "test")
        val before = dataSource.snapshot()

        try {
            service.restore("{\"schema\":2,")
            fail("损坏 JSON 应当失败")
        } catch (_: ZhijingBackupException.CorruptedJson) {
            // expected
        }
        assertEquals(before, dataSource.snapshot())

        val duplicated = before.copy(cards = before.cards + before.cards.first())
        val duplicatedJson = ZhijingBackupJson.encode(duplicated, NOW, "test")
        try {
            service.restore(duplicatedJson)
            fail("重复 ID 应当失败")
        } catch (_: ZhijingBackupException.InvalidPayload) {
            // expected
        }
        assertEquals(before, dataSource.snapshot())
    }

    @Test
    fun futureSchemaIsRejectedWithoutWriting() = runBlocking {
        seedAllTables()
        val dataSource = RoomZhijingBackupDataSource(database)
        val service = ZhijingBackupService(dataSource)
        val before = dataSource.snapshot()

        try {
            service.restore("""{"format":"zhijing-backup","schema":99,"cards":[]}""")
            fail("未来版本应当失败")
        } catch (_: ZhijingBackupException.FutureSchema) {
            // expected
        }
        assertEquals(before, dataSource.snapshot())
    }

    // ---------------------------------------------------------------------
    // Seed
    // ---------------------------------------------------------------------

    private suspend fun seedAllTables() {
        val card = KnowledgeCardEntity(
            id = "card-1",
            noteId = "note-1",
            courseName = "数据结构",
            chapter = "树",
            title = "二叉搜索树",
            summary = "左小右大",
            sourceExcerpt = "二叉搜索树中序遍历有序。",
            sourceStart = 0,
            sourceEnd = 12,
            importance = 3,
            difficulty = 3,
            tagsJson = "[\"树\"]",
            createdAt = NOW - 1000,
        )
        database.cardDao().upsert(listOf(card))
        database.questionDao().upsert(
            listOf(
                QuestionEntity(
                    id = "question-1",
                    cardId = card.id,
                    type = "CLOZE",
                    stem = "二叉搜索树的____遍历是升序。",
                    answer = "中序",
                    optionsJson = "[]",
                    explanation = "左根右",
                    sourceExcerpt = card.sourceExcerpt,
                    difficulty = 2,
                    verified = true,
                    generator = "rule-v1",
                    createdAt = NOW - 900,
                ),
            ),
        )
        database.memoryDao().upsert(
            MemoryStateEntity(
                cardId = card.id,
                stability = 3.5,
                difficulty = 4.0,
                dueAt = NOW + 86_400_000,
                lastReviewAt = NOW - 86_400_000,
                reps = 4,
                lapses = 1,
                mastery = 0.62,
                updatedAt = NOW - 86_400_000,
            ),
        )
        database.examDao().upsertTarget(
            ExamTargetEntity(
                id = "target-1",
                title = "数据结构期末",
                courseName = "数据结构",
                examDateEpochDay = 20500,
                dailyMinutes = 60,
                sourceEventId = null,
                createdAt = NOW - 800,
            ),
        )
        database.examDao().upsertPoints(
            listOf(
                ExamPointEntity(
                    id = "point-1",
                    examTargetId = "target-1",
                    year = 2025,
                    courseName = "数据结构",
                    cardId = card.id,
                    weight = 1.5,
                    sourceType = "PUBLIC",
                    sourceRef = "2025 真题",
                ),
            ),
        )
        database.answerDao().insert(
            AnswerRecordEntity(
                id = "answer-1",
                questionId = "question-1",
                cardId = card.id,
                grade = 3,
                correct = true,
                latencyMs = 8_000,
                answeredAt = NOW - 86_400_000,
            ),
        )
        database.planDao().insert(
            listOf(
                PlanItemEntity(
                    id = "plan-v1-1",
                    planDateEpochDay = 20_000,
                    cardId = card.id,
                    questionId = "question-1",
                    kind = "REVIEW",
                    minutes = 5,
                    priority = 2.0,
                    reason = "到期复习",
                    status = "PENDING",
                ),
            ),
        )
        database.reviewLogDao().insert(
            ReviewLogEntity(
                id = "log-1",
                cardId = card.id,
                rating = 3,
                stateBefore = "new",
                stabilityBefore = 0.0,
                difficultyBefore = 5.0,
                elapsedDays = 0.0,
                scheduledDays = 3,
                stateAfter = "review",
                stabilityAfter = 3.5,
                difficultyAfter = 4.0,
                schedulerVersion = "fsrs6-v1",
                reviewedAt = NOW - 86_400_000,
                latencyMs = 8_000,
                sameDay = false,
            ),
        )
        database.planV2Dao().upsertPlanItem(
            PlanItemV2Entity(
                id = "plan-target-1-card-1",
                targetId = "target-1",
                sourceId = card.id,
                planDateEpochDay = 20_000,
                startMinute = 480,
                endMinute = 485,
                locked = false,
                sourceType = "AUTO",
                originDateEpochDay = 20_000,
                sortKey = 0,
                courseName = "数据结构",
                kind = "REVIEW",
                status = "PENDING",
                reason = "到期复习",
                priority = 2.0,
            ),
        )
        database.planV2Dao().insertOverride(
            PlanOverrideEntity(
                rowId = 0,
                targetId = "target-1",
                sourceId = card.id,
                fromDateEpochDay = 20_000,
                toDateEpochDay = 20_001,
                fromStartMinute = 480,
                toStartMinute = 600,
                sequence = 1,
                undoneAt = null,
            ),
        )
        val paper = PaperEntity(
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
            createdAt = NOW - 700,
            updatedAt = NOW - 600,
        )
        database.paperDao().upsertPaper(paper)
        val paperQuestion = PaperQuestionEntity(
            id = "paper-question-1",
            paperId = paper.id,
            number = 1,
            originalNumber = 1,
            type = "SINGLE_CHOICE",
            stem = "中序遍历得到什么序列？",
            optionsJson = "[\"升序\",\"降序\"]",
            answer = "A",
            acceptedAnswersJson = "[\"A\"]",
            blankCount = 0,
            explanation = "左根右",
            score = 5.0,
            section = "选择题",
            reviewStatus = "APPROVED",
            gradingMode = "EXACT",
            parseWarningsJson = "[]",
            cardId = card.id,
            page = 1,
            bboxJson = null,
            verified = true,
            duplicateOf = null,
            difficulty = 2,
            createdAt = NOW - 500,
        )
        database.paperDao().upsertQuestion(paperQuestion)
        val tag = KnowledgeTagEntity(
            id = "tag-1",
            courseName = "数据结构",
            chapter = "树",
            name = "二叉搜索树",
            aliasesJson = "[\"BST\"]",
            weight = 1.5,
            syllabusRef = "3.2",
            createdAt = NOW - 400,
        )
        database.paperDao().upsertTag(tag)
        database.paperDao().upsertTagCardLink(
            TagCardLinkEntity(tagId = tag.id, cardId = card.id, weight = 1.0, mastery = 0.62),
        )
        database.paperDao().upsertQuestionTag(
            QuestionTagEntity(
                questionId = paperQuestion.id,
                tagId = tag.id,
                confidence = 0.95,
                source = "MANUAL",
            ),
        )
        val mockPaper = MockPaperEntity(
            id = "mock-paper-1",
            title = "数据结构模拟卷 A",
            courseName = "数据结构",
            questionIdsJson = "[\"${paperQuestion.id}\"]",
            totalScore = 5.0,
            durationMinutes = 20,
            seed = 42,
            createdAt = NOW - 300,
        )
        database.paperDao().upsertMockPaper(mockPaper)
        val attempt = MockAttemptEntity(
            id = "mock-attempt-1",
            mockPaperId = mockPaper.id,
            startedAt = NOW - 200,
            submittedAt = NOW - 100,
            objectiveScore = 5.0,
            totalScore = 5.0,
            manualPending = 0,
        )
        database.paperDao().upsertAttempt(attempt)
        database.paperDao().upsertMockAnswer(
            MockAnswerEntity(
                id = "mock-answer-1",
                attemptId = attempt.id,
                questionId = paperQuestion.id,
                userAnswer = "A",
                awardedScore = 5.0,
                correct = true,
                gradingMode = "EXACT",
                answeredAt = NOW - 150,
            ),
        )
        database.paperDao().upsertImportJob(
            ImportJobEntity(
                id = "import-1",
                fileName = "paper.md",
                sourcePath = "/downloads/paper.md",
                fileHash = "hash-1",
                parserVersion = "md-v1",
                status = "SUCCEEDED",
                paperId = paper.id,
                questionCount = 1,
                message = "导入完成",
                createdAt = NOW - 650,
                finishedAt = NOW - 600,
            ),
        )
    }

    companion object {
        private const val NOW = 1_800_000_000_000L
    }
}
