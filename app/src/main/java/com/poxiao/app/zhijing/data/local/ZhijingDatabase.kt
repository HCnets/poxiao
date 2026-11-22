package com.poxiao.app.zhijing.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.poxiao.app.zhijing.data.local.dao.PaperDao
import com.poxiao.app.zhijing.data.local.dao.PlanV2Dao
import com.poxiao.app.zhijing.data.local.dao.ReviewLogDao
import com.poxiao.app.zhijing.data.local.dao.ZhijingAnswerDao
import com.poxiao.app.zhijing.data.local.dao.ZhijingCardDao
import com.poxiao.app.zhijing.data.local.dao.ZhijingExamDao
import com.poxiao.app.zhijing.data.local.dao.ZhijingMemoryDao
import com.poxiao.app.zhijing.data.local.dao.ZhijingPlanDao
import com.poxiao.app.zhijing.data.local.dao.ZhijingQuestionDao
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

/**
 * 知径独立数据库。
 *
 * v1：cards/questions/memory/exam/answers/plan。
 * v2：加入 ReviewLog、PlanV2/Override、真题库（papers/questions/tags/mock/import jobs）。
 *
 * 迁移策略：禁止破坏式迁移；1→2 的 SQL 由 Room 导出的 schema 生成后写入 MIGRATION_1_2。
 */
@Database(
    entities = [
        KnowledgeCardEntity::class,
        QuestionEntity::class,
        MemoryStateEntity::class,
        ExamTargetEntity::class,
        ExamPointEntity::class,
        AnswerRecordEntity::class,
        PlanItemEntity::class,
        ReviewLogEntity::class,
        PlanItemV2Entity::class,
        PlanOverrideEntity::class,
        PaperEntity::class,
        PaperQuestionEntity::class,
        KnowledgeTagEntity::class,
        TagCardLinkEntity::class,
        QuestionTagEntity::class,
        MockPaperEntity::class,
        MockAttemptEntity::class,
        MockAnswerEntity::class,
        ImportJobEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class ZhijingDatabase : RoomDatabase() {

    abstract fun cardDao(): ZhijingCardDao
    abstract fun questionDao(): ZhijingQuestionDao
    abstract fun memoryDao(): ZhijingMemoryDao
    abstract fun answerDao(): ZhijingAnswerDao
    abstract fun examDao(): ZhijingExamDao
    abstract fun planDao(): ZhijingPlanDao
    abstract fun reviewLogDao(): ReviewLogDao
    abstract fun planV2Dao(): PlanV2Dao
    abstract fun paperDao(): PaperDao

    companion object {
        const val NAME: String = "zhijing.db"

        @Volatile
        private var instance: ZhijingDatabase? = null

        fun get(context: Context): ZhijingDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZhijingDatabase::class.java,
                    NAME,
                )
                    .addMigrations(*MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
        }

        /**
         * 1→2：新增 ReviewLog、PlanV2/Override、真题库。
         * 说明：以 Room 导出的 2.json 为准；若字段有调整，同步更新本迁移并跑 MigrationTest。
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `zj_review_logs` (`id` TEXT NOT NULL, `cardId` TEXT NOT NULL, `rating` INTEGER NOT NULL, `stateBefore` TEXT NOT NULL, `stabilityBefore` REAL NOT NULL, `difficultyBefore` REAL NOT NULL, `elapsedDays` REAL NOT NULL, `scheduledDays` INTEGER NOT NULL, `stateAfter` TEXT NOT NULL, `stabilityAfter` REAL NOT NULL, `difficultyAfter` REAL NOT NULL, `schedulerVersion` TEXT NOT NULL, `reviewedAt` INTEGER NOT NULL, `latencyMs` INTEGER NOT NULL, `sameDay` INTEGER NOT NULL, PRIMARY KEY(`id`))
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_review_logs_cardId` ON `zj_review_logs` (`cardId`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_review_logs_reviewedAt` ON `zj_review_logs` (`reviewedAt`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_review_logs_cardId_reviewedAt` ON `zj_review_logs` (`cardId`, `reviewedAt`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_review_logs_schedulerVersion` ON `zj_review_logs` (`schedulerVersion`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `zj_plan_v2` (`id` TEXT NOT NULL, `targetId` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `planDateEpochDay` INTEGER NOT NULL, `startMinute` INTEGER NOT NULL, `endMinute` INTEGER NOT NULL, `locked` INTEGER NOT NULL, `sourceType` TEXT NOT NULL, `originDateEpochDay` INTEGER NOT NULL, `sortKey` INTEGER NOT NULL, `courseName` TEXT NOT NULL, `kind` TEXT NOT NULL, `status` TEXT NOT NULL, `reason` TEXT NOT NULL, `priority` REAL NOT NULL, PRIMARY KEY(`id`))
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_plan_v2_targetId_planDateEpochDay` ON `zj_plan_v2` (`targetId`, `planDateEpochDay`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_plan_v2_planDateEpochDay` ON `zj_plan_v2` (`planDateEpochDay`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_plan_v2_sourceId` ON `zj_plan_v2` (`sourceId`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_plan_v2_locked` ON `zj_plan_v2` (`locked`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_plan_v2_status` ON `zj_plan_v2` (`status`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `zj_plan_overrides` (`rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `targetId` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `fromDateEpochDay` INTEGER NOT NULL, `toDateEpochDay` INTEGER NOT NULL, `fromStartMinute` INTEGER NOT NULL, `toStartMinute` INTEGER NOT NULL, `sequence` INTEGER NOT NULL, `undoneAt` INTEGER)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_plan_overrides_targetId_sourceId` ON `zj_plan_overrides` (`targetId`, `sourceId`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_plan_overrides_undoneAt` ON `zj_plan_overrides` (`undoneAt`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_zj_plan_overrides_sequence` ON `zj_plan_overrides` (`sequence`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_papers` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `courseName` TEXT NOT NULL, `year` INTEGER, `examType` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `license` TEXT NOT NULL, `sourceUrl` TEXT NOT NULL, `fileHash` TEXT, `parseStatus` TEXT NOT NULL, `parseError` TEXT, `parserVersion` TEXT NOT NULL, `assetPath` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))
                """.trimIndent())
                db.execSQL("""
CREATE UNIQUE INDEX IF NOT EXISTS `index_pap_papers_fileHash` ON `pap_papers` (`fileHash`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_papers_courseName` ON `pap_papers` (`courseName`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_papers_year` ON `pap_papers` (`year`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_papers_parseStatus` ON `pap_papers` (`parseStatus`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_papers_createdAt` ON `pap_papers` (`createdAt`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_questions` (`id` TEXT NOT NULL, `paperId` TEXT NOT NULL, `number` INTEGER NOT NULL, `originalNumber` INTEGER NOT NULL, `type` TEXT NOT NULL, `stem` TEXT NOT NULL, `optionsJson` TEXT NOT NULL, `answer` TEXT NOT NULL, `acceptedAnswersJson` TEXT NOT NULL, `blankCount` INTEGER NOT NULL, `explanation` TEXT NOT NULL, `score` REAL NOT NULL, `section` TEXT NOT NULL, `reviewStatus` TEXT NOT NULL, `gradingMode` TEXT NOT NULL, `parseWarningsJson` TEXT NOT NULL, `cardId` TEXT, `page` INTEGER, `bboxJson` TEXT, `verified` INTEGER NOT NULL, `duplicateOf` TEXT, `difficulty` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`paperId`) REFERENCES `pap_papers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )
                """.trimIndent())
                db.execSQL("""
CREATE UNIQUE INDEX IF NOT EXISTS `index_pap_questions_paperId_number` ON `pap_questions` (`paperId`, `number`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_questions_type` ON `pap_questions` (`type`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_questions_reviewStatus` ON `pap_questions` (`reviewStatus`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_questions_duplicateOf` ON `pap_questions` (`duplicateOf`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_questions_cardId` ON `pap_questions` (`cardId`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_tags` (`id` TEXT NOT NULL, `courseName` TEXT NOT NULL, `chapter` TEXT NOT NULL, `name` TEXT NOT NULL, `aliasesJson` TEXT NOT NULL, `weight` REAL NOT NULL, `syllabusRef` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))
                """.trimIndent())
                db.execSQL("""
CREATE UNIQUE INDEX IF NOT EXISTS `index_pap_tags_courseName_name` ON `pap_tags` (`courseName`, `name`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_tags_courseName` ON `pap_tags` (`courseName`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_tags_chapter` ON `pap_tags` (`chapter`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_tag_cards` (`tagId` TEXT NOT NULL, `cardId` TEXT NOT NULL, `weight` REAL NOT NULL, `mastery` REAL, PRIMARY KEY(`tagId`, `cardId`), FOREIGN KEY(`tagId`) REFERENCES `pap_tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_tag_cards_tagId` ON `pap_tag_cards` (`tagId`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_tag_cards_cardId` ON `pap_tag_cards` (`cardId`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_question_tags` (`questionId` TEXT NOT NULL, `tagId` TEXT NOT NULL, `confidence` REAL NOT NULL, `source` TEXT NOT NULL, PRIMARY KEY(`questionId`, `tagId`), FOREIGN KEY(`questionId`) REFERENCES `pap_questions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`tagId`) REFERENCES `pap_tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_question_tags_questionId` ON `pap_question_tags` (`questionId`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_question_tags_tagId` ON `pap_question_tags` (`tagId`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_mock_papers` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `courseName` TEXT NOT NULL, `questionIdsJson` TEXT NOT NULL, `totalScore` REAL NOT NULL, `durationMinutes` INTEGER NOT NULL, `seed` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_mock_papers_courseName` ON `pap_mock_papers` (`courseName`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_mock_papers_createdAt` ON `pap_mock_papers` (`createdAt`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_mock_attempts` (`id` TEXT NOT NULL, `mockPaperId` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `submittedAt` INTEGER, `objectiveScore` REAL NOT NULL, `totalScore` REAL NOT NULL, `manualPending` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`mockPaperId`) REFERENCES `pap_mock_papers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_mock_attempts_mockPaperId` ON `pap_mock_attempts` (`mockPaperId`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_mock_attempts_startedAt` ON `pap_mock_attempts` (`startedAt`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_mock_answers` (`id` TEXT NOT NULL, `attemptId` TEXT NOT NULL, `questionId` TEXT NOT NULL, `userAnswer` TEXT NOT NULL, `awardedScore` REAL NOT NULL, `correct` INTEGER, `gradingMode` TEXT NOT NULL, `answeredAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`attemptId`) REFERENCES `pap_mock_attempts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`questionId`) REFERENCES `pap_questions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )
                """.trimIndent())
                db.execSQL("""
CREATE UNIQUE INDEX IF NOT EXISTS `index_pap_mock_answers_attemptId_questionId` ON `pap_mock_answers` (`attemptId`, `questionId`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_mock_answers_questionId` ON `pap_mock_answers` (`questionId`)
                """.trimIndent())
                db.execSQL("""
CREATE TABLE IF NOT EXISTS `pap_import_jobs` (`id` TEXT NOT NULL, `fileName` TEXT NOT NULL, `sourcePath` TEXT NOT NULL, `fileHash` TEXT NOT NULL, `parserVersion` TEXT NOT NULL, `status` TEXT NOT NULL, `paperId` TEXT, `questionCount` INTEGER NOT NULL, `message` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `finishedAt` INTEGER, PRIMARY KEY(`id`))
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_import_jobs_fileHash` ON `pap_import_jobs` (`fileHash`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_import_jobs_paperId` ON `pap_import_jobs` (`paperId`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_import_jobs_status` ON `pap_import_jobs` (`status`)
                """.trimIndent())
                db.execSQL("""
CREATE INDEX IF NOT EXISTS `index_pap_import_jobs_createdAt` ON `pap_import_jobs` (`createdAt`)
                """.trimIndent())
            }
        }

        private val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        fun resetForTest() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}
