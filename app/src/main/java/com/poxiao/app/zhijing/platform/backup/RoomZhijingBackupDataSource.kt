package com.poxiao.app.zhijing.platform.backup

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.data.local.entity.PlanOverrideEntity

/**
 * 生产数据源：只连接知径独立库 `zhijing.db`。
 *
 * 关键保证：
 * - 构造函数只接受 [ZhijingDatabase]，没有 `Context`，也没有主库 `AppDatabase` 入口；
 * - 读取覆盖 19 张表，包含 ReviewLog、PlanV2/Override 与真题库；
 * - [replaceAll] / [clearAll] 都在 `RoomDatabase.withTransaction` 内执行；
 * - 插入顺序遵守外键父子关系，清空顺序相反，避免 CASCADE 与约束冲突。
 *
 * 实现直接使用现有 DAO（而不是 `ZhijingRepository` 的领域模型），
 * 原因：备份必须逐字段保真；领域模型会丢掉 schedulerVersion、
 * tagsJson/optionsJson 的原始形态，并引入 LocalDate/枚举转换。
 */
class RoomZhijingBackupDataSource(
    private val db: ZhijingDatabase,
) : ZhijingBackupDataSource {

    override suspend fun snapshot(): ZhijingBackupSnapshot = db.withTransaction {
        val paperDao = db.paperDao()
        ZhijingBackupSnapshot(
            targets = db.examDao().targets(),
            examPoints = db.examDao().allPointsForExport(),
            cards = db.cardDao().all(),
            questions = db.questionDao().allForExport(),
            memoryStates = db.memoryDao().all(),
            answers = db.answerDao().allForExport(),
            planItems = db.planDao().allForExport(),
            reviewLogs = db.reviewLogDao().all(),
            planV2 = db.planV2Dao().allForExport(),
            planOverrides = readPlanOverrides(),
            papers = paperDao.papers(),
            paperQuestions = paperDao.allQuestions(),
            paperTags = paperDao.tags(),
            paperTagCards = paperDao.allTagCardLinks(),
            paperQuestionTags = paperDao.allQuestionTags(),
            mockPapers = paperDao.mockPapers(),
            mockAttempts = paperDao.allAttempts(),
            mockAnswers = paperDao.allMockAnswers(),
            importJobs = paperDao.allImportJobs(),
        )
    }

    override suspend fun replaceAll(snapshot: ZhijingBackupSnapshot) {
        db.withTransaction {
            clearAllInternal()
            insertAllInternal(snapshot)
        }
    }

    override suspend fun clearAll() {
        db.withTransaction {
            clearAllInternal()
        }
    }

    // ---------------------------------------------------------------------
    // 写入
    // ---------------------------------------------------------------------

    private suspend fun insertAllInternal(snapshot: ZhijingBackupSnapshot) {
        val paperDao = db.paperDao()
        val examDao = db.examDao()

        // 学习引擎 v1
        snapshot.targets.forEach { examDao.upsertTarget(it) }
        if (snapshot.examPoints.isNotEmpty()) examDao.upsertPoints(snapshot.examPoints)
        if (snapshot.cards.isNotEmpty()) db.cardDao().upsert(snapshot.cards)
        if (snapshot.questions.isNotEmpty()) db.questionDao().upsert(snapshot.questions)
        snapshot.memoryStates.forEach { db.memoryDao().upsert(it) }
        snapshot.answers.forEach { db.answerDao().insert(it) }
        if (snapshot.planItems.isNotEmpty()) db.planDao().insert(snapshot.planItems)

        // v2：日志是事实源，ABORT 冲突语义由恢复前校验兜底
        if (snapshot.reviewLogs.isNotEmpty()) {
            db.reviewLogDao().insertAll(snapshot.reviewLogs)
        }
        if (snapshot.planV2.isNotEmpty()) {
            db.planV2Dao().upsertPlanItems(snapshot.planV2)
        }
        if (snapshot.planOverrides.isNotEmpty()) {
            db.planV2Dao().insertOverrides(snapshot.planOverrides.map { it.toEntity() })
        }

        // 真题库：父母先于子女
        if (snapshot.papers.isNotEmpty()) paperDao.upsertPapers(snapshot.papers)
        if (snapshot.paperQuestions.isNotEmpty()) paperDao.upsertQuestions(snapshot.paperQuestions)
        if (snapshot.paperTags.isNotEmpty()) paperDao.upsertTags(snapshot.paperTags)
        if (snapshot.paperTagCards.isNotEmpty()) paperDao.upsertTagCardLinks(snapshot.paperTagCards)
        if (snapshot.paperQuestionTags.isNotEmpty()) {
            paperDao.upsertQuestionTags(snapshot.paperQuestionTags)
        }
        snapshot.mockPapers.forEach { paperDao.upsertMockPaper(it) }
        snapshot.mockAttempts.forEach { paperDao.upsertAttempt(it) }
        if (snapshot.mockAnswers.isNotEmpty()) paperDao.upsertMockAnswers(snapshot.mockAnswers)
        snapshot.importJobs.forEach { paperDao.upsertImportJob(it) }
    }

    // ---------------------------------------------------------------------
    // 清空
    // ---------------------------------------------------------------------

    private suspend fun clearAllInternal() {
        val paperDao = db.paperDao()

        // 子女先删，避免 FK 约束与 CASCADE 顺序问题。
        paperDao.clearMockAnswers()
        paperDao.clearAttempts()
        paperDao.clearMockPapers()
        paperDao.clearQuestionTags()
        paperDao.clearTagCardLinks()
        paperDao.clearQuestions()
        paperDao.clearTags()
        paperDao.clearPapers()
        paperDao.clearImportJobs()

        db.planV2Dao().clearOverrides()
        db.planV2Dao().clear()
        db.reviewLogDao().clear()

        // v1 七张表：按子表 → 父表顺序清空。
        val examDao = db.examDao()
        db.planDao().clear()
        db.answerDao().clear()
        db.memoryDao().clear()
        db.questionDao().clear()
        db.cardDao().clear()
        examDao.clearPoints()
        examDao.clearTargets()
    }

    // ---------------------------------------------------------------------
    // PlanOverride 读取（DAO 没有“全部”接口，用同库只读查询补齐）
    // ---------------------------------------------------------------------

    private fun readPlanOverrides(): List<PlanOverrideBackup> {
        val sql = """
            SELECT targetId, sourceId, fromDateEpochDay, toDateEpochDay,
                   fromStartMinute, toStartMinute, sequence, undoneAt
            FROM zj_plan_overrides
            ORDER BY sequence, rowId
        """.trimIndent()
        val rows = mutableListOf<PlanOverrideBackup>()
        db.query(SimpleSQLiteQuery(sql)).use { cursor ->
            while (cursor.moveToNext()) {
                rows += PlanOverrideBackup(
                    targetId = cursor.getString(0),
                    sourceId = cursor.getString(1),
                    fromDateEpochDay = cursor.getLong(2),
                    toDateEpochDay = cursor.getLong(3),
                    fromStartMinute = cursor.getInt(4),
                    toStartMinute = cursor.getInt(5),
                    sequence = cursor.getLong(6),
                    undoneAt = if (cursor.isNull(7)) null else cursor.getLong(7),
                )
            }
        }
        return rows
    }
}

private fun PlanOverrideBackup.toEntity(): PlanOverrideEntity = PlanOverrideEntity(
    // rowId 由 SQLite 重新分配；业务定位依赖 targetId + sourceId + sequence。
    rowId = 0L,
    targetId = targetId,
    sourceId = sourceId,
    fromDateEpochDay = fromDateEpochDay,
    toDateEpochDay = toDateEpochDay,
    fromStartMinute = fromStartMinute,
    toStartMinute = toStartMinute,
    sequence = sequence,
    undoneAt = undoneAt,
)
