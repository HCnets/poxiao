package com.poxiao.app.zhijing.platform.migration

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 真实 Room 数据库的 1→2 迁移测试（仪器测试）。
 *
 * 为什么要手工构造 v1 库：
 * - 当前 `ZhijingDatabase` 已是 version=2，无法直接“打开一个 v1”；
 * - 项目未引入 `androidx.room:room-testing`，因此不用 MigrationTestHelper；
 * - 这里按导出的 `schemas/.../1.json` 原样建表、写入 v1 的 identityHash，
 *   然后让 Room 用生产 `MIGRATION_1_2` 升级并做完整 schema 校验。
 *
 * 运行前置（`app/build.gradle.kts` 的 `dependencies` 需要由集成方补充；
 * D7 任务禁止修改该文件）：
 * ```
 * androidTestImplementation("androidx.test:core:1.6.1")
 * androidTestImplementation("androidx.test:runner:1.6.2")
 * androidTestImplementation("androidx.test.ext:junit:1.2.1")
 * ```
 * 然后在已连接设备/模拟器上执行：
 * ```
 * ./gradlew :app:connectedDebugAndroidTest --tests "*ZhijingMigrationInstrumentedTest"
 * ```
 * 若只想编译 androidTest：
 * ```
 * ./gradlew :app:assembleDebugAndroidTest
 * ```
 */
@RunWith(AndroidJUnit4::class)
class ZhijingMigrationInstrumentedTest {

    private lateinit var context: Context
    private var database: ZhijingDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(DB_NAME)
        createVersion1Database()
    }

    @After
    fun tearDown() {
        database?.close()
        database = null
        context.deleteDatabase(DB_NAME)
    }

    @Test
    fun migration1To2_createsAllTablesColumnsAndIndices() {
        val support = openMigratedDatabase()
        assertEquals(2, support.version)

        for ((table, expectedColumns) in EXPECTED_TABLE_COLUMNS) {
            assertTrue("迁移后缺少表：$table", tableExists(support, table))
            val actual = columnNames(support, table)
            for (column in expectedColumns) {
                assertTrue("表 $table 缺少列 $column，实际列：$actual", column in actual)
            }
        }

        val indices = indexNames(support)
        for (expected in EXPECTED_INDEX_NAMES) {
            assertTrue("迁移后缺少索引：$expected", expected in indices)
        }
    }

    @Test
    fun migration1To2_preservesV1Rows() {
        val support = openMigratedDatabase()

        support.query("SELECT id, title, chapter FROM zj_cards WHERE id = 'card-v1'").use { cursor ->
            assertTrue("v1 卡片在迁移后丢失", cursor.moveToFirst())
            assertEquals("card-v1", cursor.getString(0))
            assertEquals("迁移前的卡", cursor.getString(1))
            assertEquals("树", cursor.getString(2))
        }

        support.query("SELECT title FROM zj_exam_targets WHERE id = 'target-v1'").use { cursor ->
            assertTrue("v1 考试目标在迁移后丢失", cursor.moveToFirst())
            assertEquals("迁移前的考试", cursor.getString(0))
        }

        support.query("SELECT COUNT(*) FROM zj_cards").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
    }

    // ---------------------------------------------------------------------
    // 打开与查询
    // ---------------------------------------------------------------------

    private fun openMigratedDatabase(): SupportSQLiteDatabase {
        val db = Room.databaseBuilder(
            context,
            ZhijingDatabase::class.java,
            DB_NAME,
        )
            .addMigrations(ZhijingDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        database = db
        return db.openHelper.writableDatabase
    }

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean {
        db.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf<Any>(table),
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    private fun columnNames(db: SupportSQLiteDatabase, table: String): Set<String> {
        val names = linkedSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                names += cursor.getString(nameIndex)
            }
        }
        return names
    }

    private fun indexNames(db: SupportSQLiteDatabase): Set<String> {
        val names = linkedSetOf<String>()
        db.query(
            "SELECT name FROM sqlite_master WHERE type = 'index' AND name NOT LIKE 'sqlite_%'",
        ).use { cursor ->
            while (cursor.moveToNext()) names += cursor.getString(0)
        }
        return names
    }

    // ---------------------------------------------------------------------
    // v1 数据库构造
    // ---------------------------------------------------------------------

    private fun createVersion1Database() {
        val file: File = context.getDatabasePath(DB_NAME)
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            V1_SCHEMA_SQL.forEach(db::execSQL)
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table " +
                    "(id INTEGER PRIMARY KEY, identity_hash TEXT)",
            )
            db.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                    "VALUES (42, '$V1_IDENTITY_HASH')",
            )
            db.execSQL(
                """
                INSERT INTO zj_cards
                    (id, noteId, courseName, chapter, title, summary, sourceExcerpt,
                     sourceStart, sourceEnd, importance, difficulty, tagsJson, createdAt)
                VALUES
                    ('card-v1', 'note-v1', '数据结构', '树', '迁移前的卡',
                     '摘要', '原文出处', 0, 4, 2, 3, '[]', 1700000000000)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO zj_exam_targets
                    (id, title, courseName, examDateEpochDay, dailyMinutes, sourceEventId, createdAt)
                VALUES
                    ('target-v1', '迁移前的考试', '数据结构', 20500, 30, NULL, 1700000000000)
                """.trimIndent(),
            )
            db.version = 1
        } finally {
            db.close()
        }
    }

    companion object {
        private const val DB_NAME = "zhijing-migration-instrumented.db"

        /** 与 `schemas/com.poxiao.../1.json` 的 identityHash 完全一致。 */
        private const val V1_IDENTITY_HASH = "39806e2463841d790ef3b058c73d1aaf"

        private val V1_SCHEMA_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `zj_cards` (`id` TEXT NOT NULL, `noteId` TEXT NOT NULL, `courseName` TEXT NOT NULL, `chapter` TEXT, `title` TEXT NOT NULL, `summary` TEXT NOT NULL, `sourceExcerpt` TEXT NOT NULL, `sourceStart` INTEGER NOT NULL, `sourceEnd` INTEGER NOT NULL, `importance` INTEGER NOT NULL, `difficulty` INTEGER NOT NULL, `tagsJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_zj_cards_noteId` ON `zj_cards` (`noteId`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_cards_courseName` ON `zj_cards` (`courseName`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_cards_createdAt` ON `zj_cards` (`createdAt`)",
            "CREATE TABLE IF NOT EXISTS `zj_questions` (`id` TEXT NOT NULL, `cardId` TEXT NOT NULL, `type` TEXT NOT NULL, `stem` TEXT NOT NULL, `answer` TEXT NOT NULL, `optionsJson` TEXT NOT NULL, `explanation` TEXT NOT NULL, `sourceExcerpt` TEXT NOT NULL, `difficulty` INTEGER NOT NULL, `verified` INTEGER NOT NULL, `generator` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_zj_questions_cardId` ON `zj_questions` (`cardId`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_questions_type` ON `zj_questions` (`type`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_questions_verified` ON `zj_questions` (`verified`)",
            "CREATE TABLE IF NOT EXISTS `zj_memory` (`cardId` TEXT NOT NULL, `stability` REAL NOT NULL, `difficulty` REAL NOT NULL, `dueAt` INTEGER NOT NULL, `lastReviewAt` INTEGER, `reps` INTEGER NOT NULL, `lapses` INTEGER NOT NULL, `mastery` REAL NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`cardId`))",
            "CREATE INDEX IF NOT EXISTS `index_zj_memory_dueAt` ON `zj_memory` (`dueAt`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_memory_mastery` ON `zj_memory` (`mastery`)",
            "CREATE TABLE IF NOT EXISTS `zj_exam_targets` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `courseName` TEXT NOT NULL, `examDateEpochDay` INTEGER NOT NULL, `dailyMinutes` INTEGER NOT NULL, `sourceEventId` TEXT, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_zj_exam_targets_examDateEpochDay` ON `zj_exam_targets` (`examDateEpochDay`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_exam_targets_courseName` ON `zj_exam_targets` (`courseName`)",
            "CREATE TABLE IF NOT EXISTS `zj_exam_points` (`id` TEXT NOT NULL, `examTargetId` TEXT NOT NULL, `year` INTEGER NOT NULL, `courseName` TEXT NOT NULL, `cardId` TEXT, `weight` REAL NOT NULL, `sourceType` TEXT NOT NULL, `sourceRef` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_zj_exam_points_examTargetId` ON `zj_exam_points` (`examTargetId`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_exam_points_cardId` ON `zj_exam_points` (`cardId`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_exam_points_year` ON `zj_exam_points` (`year`)",
            "CREATE TABLE IF NOT EXISTS `zj_answers` (`id` TEXT NOT NULL, `questionId` TEXT NOT NULL, `cardId` TEXT NOT NULL, `grade` INTEGER NOT NULL, `correct` INTEGER NOT NULL, `latencyMs` INTEGER NOT NULL, `answeredAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_zj_answers_cardId` ON `zj_answers` (`cardId`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_answers_questionId` ON `zj_answers` (`questionId`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_answers_answeredAt` ON `zj_answers` (`answeredAt`)",
            "CREATE TABLE IF NOT EXISTS `zj_plan` (`id` TEXT NOT NULL, `planDateEpochDay` INTEGER NOT NULL, `cardId` TEXT NOT NULL, `questionId` TEXT, `kind` TEXT NOT NULL, `minutes` INTEGER NOT NULL, `priority` REAL NOT NULL, `reason` TEXT NOT NULL, `status` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_zj_plan_planDateEpochDay` ON `zj_plan` (`planDateEpochDay`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_plan_cardId` ON `zj_plan` (`cardId`)",
            "CREATE INDEX IF NOT EXISTS `index_zj_plan_status` ON `zj_plan` (`status`)",
        )

        private val EXPECTED_TABLE_COLUMNS: Map<String, List<String>> = linkedMapOf(
            "zj_cards" to listOf("id", "noteId", "courseName", "chapter", "title", "summary", "sourceExcerpt", "sourceStart", "sourceEnd", "importance", "difficulty", "tagsJson", "createdAt"),
            "zj_questions" to listOf("id", "cardId", "type", "stem", "answer", "optionsJson", "explanation", "sourceExcerpt", "difficulty", "verified", "generator", "createdAt"),
            "zj_memory" to listOf("cardId", "stability", "difficulty", "dueAt", "lastReviewAt", "reps", "lapses", "mastery", "updatedAt"),
            "zj_exam_targets" to listOf("id", "title", "courseName", "examDateEpochDay", "dailyMinutes", "sourceEventId", "createdAt"),
            "zj_exam_points" to listOf("id", "examTargetId", "year", "courseName", "cardId", "weight", "sourceType", "sourceRef"),
            "zj_answers" to listOf("id", "questionId", "cardId", "grade", "correct", "latencyMs", "answeredAt"),
            "zj_plan" to listOf("id", "planDateEpochDay", "cardId", "questionId", "kind", "minutes", "priority", "reason", "status"),
            "zj_review_logs" to listOf("id", "cardId", "rating", "stateBefore", "stabilityBefore", "difficultyBefore", "elapsedDays", "scheduledDays", "stateAfter", "stabilityAfter", "difficultyAfter", "schedulerVersion", "reviewedAt", "latencyMs", "sameDay"),
            "zj_plan_v2" to listOf("id", "targetId", "sourceId", "planDateEpochDay", "startMinute", "endMinute", "locked", "sourceType", "originDateEpochDay", "sortKey", "courseName", "kind", "status", "reason", "priority"),
            "zj_plan_overrides" to listOf("rowId", "targetId", "sourceId", "fromDateEpochDay", "toDateEpochDay", "fromStartMinute", "toStartMinute", "sequence", "undoneAt"),
            "pap_papers" to listOf("id", "title", "courseName", "year", "examType", "sourceType", "license", "sourceUrl", "fileHash", "parseStatus", "parseError", "parserVersion", "assetPath", "createdAt", "updatedAt"),
            "pap_questions" to listOf("id", "paperId", "number", "originalNumber", "type", "stem", "optionsJson", "answer", "acceptedAnswersJson", "blankCount", "explanation", "score", "section", "reviewStatus", "gradingMode", "parseWarningsJson", "cardId", "page", "bboxJson", "verified", "duplicateOf", "difficulty", "createdAt"),
            "pap_tags" to listOf("id", "courseName", "chapter", "name", "aliasesJson", "weight", "syllabusRef", "createdAt"),
            "pap_tag_cards" to listOf("tagId", "cardId", "weight", "mastery"),
            "pap_question_tags" to listOf("questionId", "tagId", "confidence", "source"),
            "pap_mock_papers" to listOf("id", "title", "courseName", "questionIdsJson", "totalScore", "durationMinutes", "seed", "createdAt"),
            "pap_mock_attempts" to listOf("id", "mockPaperId", "startedAt", "submittedAt", "objectiveScore", "totalScore", "manualPending"),
            "pap_mock_answers" to listOf("id", "attemptId", "questionId", "userAnswer", "awardedScore", "correct", "gradingMode", "answeredAt"),
            "pap_import_jobs" to listOf("id", "fileName", "sourcePath", "fileHash", "parserVersion", "status", "paperId", "questionCount", "message", "createdAt", "finishedAt"),
        )

        private val EXPECTED_INDEX_NAMES: Set<String> = setOf(
            "index_zj_cards_noteId", "index_zj_cards_courseName", "index_zj_cards_createdAt",
            "index_zj_questions_cardId", "index_zj_questions_type", "index_zj_questions_verified",
            "index_zj_memory_dueAt", "index_zj_memory_mastery", "index_zj_exam_targets_examDateEpochDay",
            "index_zj_exam_targets_courseName", "index_zj_exam_points_examTargetId", "index_zj_exam_points_cardId",
            "index_zj_exam_points_year", "index_zj_answers_cardId", "index_zj_answers_questionId",
            "index_zj_answers_answeredAt", "index_zj_plan_planDateEpochDay", "index_zj_plan_cardId",
            "index_zj_plan_status", "index_zj_review_logs_cardId", "index_zj_review_logs_reviewedAt",
            "index_zj_review_logs_cardId_reviewedAt", "index_zj_review_logs_schedulerVersion",
            "index_zj_plan_v2_targetId_planDateEpochDay", "index_zj_plan_v2_planDateEpochDay",
            "index_zj_plan_v2_sourceId", "index_zj_plan_v2_locked", "index_zj_plan_v2_status",
            "index_zj_plan_overrides_targetId_sourceId", "index_zj_plan_overrides_undoneAt",
            "index_zj_plan_overrides_sequence", "index_pap_papers_fileHash", "index_pap_papers_courseName",
            "index_pap_papers_year", "index_pap_papers_parseStatus", "index_pap_papers_createdAt",
            "index_pap_questions_paperId_number", "index_pap_questions_type", "index_pap_questions_reviewStatus",
            "index_pap_questions_duplicateOf", "index_pap_questions_cardId", "index_pap_tags_courseName_name",
            "index_pap_tags_courseName", "index_pap_tags_chapter", "index_pap_tag_cards_tagId",
            "index_pap_tag_cards_cardId", "index_pap_question_tags_questionId", "index_pap_question_tags_tagId",
            "index_pap_mock_papers_courseName", "index_pap_mock_papers_createdAt",
            "index_pap_mock_attempts_mockPaperId", "index_pap_mock_attempts_startedAt",
            "index_pap_mock_answers_attemptId_questionId", "index_pap_mock_answers_questionId",
            "index_pap_import_jobs_fileHash", "index_pap_import_jobs_paperId", "index_pap_import_jobs_status",
            "index_pap_import_jobs_createdAt",
        )
    }
}
