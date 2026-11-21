package com.poxiao.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.poxiao.app.data.local.dao.ChallengeDao
import com.poxiao.app.data.local.dao.NoteAttachmentDao
import com.poxiao.app.data.local.dao.NoteChallengeDao
import com.poxiao.app.data.local.dao.NoteDao
import com.poxiao.app.data.local.entity.ChallengeAttemptEntity
import com.poxiao.app.data.local.entity.ChallengeLevelEntity
import com.poxiao.app.data.local.entity.ChallengeQuestionEntity
import com.poxiao.app.data.local.entity.ChallengeWrongQuestionEntity
import com.poxiao.app.data.local.entity.NoteAttachmentEntity
import com.poxiao.app.data.local.entity.NoteChallengeProgressEntity
import com.poxiao.app.data.local.entity.NoteChallengeQuestionEntity
import com.poxiao.app.data.local.entity.NoteChallengeSetEntity
import com.poxiao.app.data.local.entity.NoteEntity
import com.poxiao.app.data.local.entity.NoteGroupEntity
import com.poxiao.app.data.local.entity.NoteKnowledgePointEntity

/**
 * Forge 笔记闯关系统 Room 数据库。
 *
 * 数据库名：poxiao_forge.db
 * 当前版本：3 (B7: 新增 note_challenge_sets/questions/progress 表)
 *
 * v1.31.0 Forge 批次 B0：
 * - 仅建立空库骨架，不迁移 CourseNoteStore
 * - 使用 fallbackToDestructiveMigration(false) 防止意外数据丢失
 * - exportSchema = true 用于版本升级时检查 schema 变更
 */
@Database(
    entities = [
        NoteEntity::class,
        NoteAttachmentEntity::class,
        NoteGroupEntity::class,
        NoteKnowledgePointEntity::class,
        ChallengeLevelEntity::class,
        ChallengeQuestionEntity::class,
        ChallengeAttemptEntity::class,
        ChallengeWrongQuestionEntity::class,
        NoteChallengeSetEntity::class,
        NoteChallengeQuestionEntity::class,
        NoteChallengeProgressEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao
    abstract fun noteAttachmentDao(): NoteAttachmentDao
    abstract fun challengeDao(): ChallengeDao
    abstract fun noteChallengeDao(): NoteChallengeDao

    companion object {
        private const val DB_NAME = "poxiao_forge.db"

        /** v1→v2: B3-FIX-01 为 notes 表添加 groupName 字段 */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN groupName TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v2→v3: B7 新增 note_challenge_sets/questions/progress 三张表 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS note_challenge_sets (
                        id TEXT NOT NULL PRIMARY KEY,
                        sourceNoteId TEXT NOT NULL,
                        title TEXT NOT NULL DEFAULT '',
                        courseName TEXT NOT NULL DEFAULT '',
                        questionCount INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY (sourceNoteId) REFERENCES notes(id) ON DELETE CASCADE
                    )
                """)
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS note_challenge_questions (
                        id TEXT NOT NULL PRIMARY KEY,
                        setId TEXT NOT NULL,
                        sourceNoteId TEXT NOT NULL DEFAULT '',
                        type TEXT NOT NULL DEFAULT 'fill_blank',
                        stem TEXT NOT NULL DEFAULT '',
                        answer TEXT NOT NULL DEFAULT '',
                        optionsJson TEXT NOT NULL DEFAULT '[]',
                        explanation TEXT NOT NULL DEFAULT '',
                        difficulty INTEGER NOT NULL DEFAULT 1,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY (setId) REFERENCES note_challenge_sets(id) ON DELETE CASCADE
                    )
                """)
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS note_challenge_progress (
                        id TEXT NOT NULL PRIMARY KEY,
                        setId TEXT NOT NULL,
                        questionId TEXT NOT NULL,
                        answeredAt INTEGER NOT NULL DEFAULT 0,
                        userAnswer TEXT NOT NULL DEFAULT '',
                        isCorrect INTEGER NOT NULL DEFAULT 0,
                        elapsedMs INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY (setId) REFERENCES note_challenge_sets(id) ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_note_challenge_sets_sourceNoteId ON note_challenge_sets(sourceNoteId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_note_challenge_questions_setId ON note_challenge_questions(setId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_note_challenge_questions_sourceNoteId ON note_challenge_questions(sourceNoteId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_note_challenge_progress_setId ON note_challenge_progress(setId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_note_challenge_progress_questionId ON note_challenge_progress(questionId)")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(false)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
