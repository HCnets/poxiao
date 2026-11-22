package com.poxiao.app.zhijing.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.poxiao.app.zhijing.data.local.entity.PlanItemV2Entity
import com.poxiao.app.zhijing.data.local.entity.PlanOverrideEntity

/**
 * 计划 v2 与 override 的 DAO。
 *
 * 只新增表与接口，不修改 ZhijingDatabase / ZhijingDaos；
 * 由装配方在 ZhijingDatabase 中注册 PlanItemV2Entity、PlanOverrideEntity 和本 DAO。
 *
 * "delete auto by target/date" 严格遵循 D3 语义：
 * 只删 sourceType = 'AUTO' 且 locked = 0 且 status != 'DONE' 的项。
 */
@Dao
interface PlanV2Dao {

    // ---- plan items ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlanItems(items: List<PlanItemV2Entity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlanItem(item: PlanItemV2Entity)

    @Query(
        """
        DELETE FROM zj_plan_v2
        WHERE targetId = :targetId
          AND planDateEpochDay = :planDateEpochDay
          AND sourceType = 'AUTO'
          AND locked = 0
          AND status != 'DONE'
        """,
    )
    suspend fun deleteAutoByTargetDate(targetId: String, planDateEpochDay: Long): Int

    @Query(
        """
        DELETE FROM zj_plan_v2
        WHERE targetId = :targetId
          AND planDateEpochDay IN (:planDateEpochDays)
          AND sourceType = 'AUTO'
          AND locked = 0
          AND status != 'DONE'
        """,
    )
    suspend fun deleteAutoByTargetDates(targetId: String, planDateEpochDays: List<Long>): Int

    @Query(
        """
        DELETE FROM zj_plan_v2
        WHERE targetId = :targetId
          AND planDateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
          AND sourceType = 'AUTO'
          AND locked = 0
          AND status != 'DONE'
        """,
    )
    suspend fun deleteAutoByTargetRange(
        targetId: String,
        fromEpochDay: Long,
        toEpochDay: Long,
    ): Int

    @Query(
        """
        UPDATE zj_plan_v2
        SET planDateEpochDay = :planDateEpochDay,
            startMinute = :startMinute,
            endMinute = :endMinute
        WHERE id = :id
        """,
    )
    suspend fun updateDateAndTime(
        id: String,
        planDateEpochDay: Long,
        startMinute: Int,
        endMinute: Int,
    ): Int

    @Query("UPDATE zj_plan_v2 SET planDateEpochDay = :planDateEpochDay WHERE id = :id")
    suspend fun updateDate(id: String, planDateEpochDay: Long): Int

    @Query("UPDATE zj_plan_v2 SET locked = :locked WHERE id = :id")
    suspend fun updateLocked(id: String, locked: Boolean): Int

    @Query("UPDATE zj_plan_v2 SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String): Int

    @Query(
        """
        SELECT * FROM zj_plan_v2
        WHERE targetId = :targetId AND planDateEpochDay = :planDateEpochDay
        ORDER BY startMinute, sortKey, id
        """,
    )
    suspend fun planForTargetDate(
        targetId: String,
        planDateEpochDay: Long,
    ): List<PlanItemV2Entity>

    @Query(
        """
        SELECT * FROM zj_plan_v2
        WHERE targetId = :targetId AND planDateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        ORDER BY planDateEpochDay, startMinute, sortKey, id
        """,
    )
    suspend fun planForTargetRange(
        targetId: String,
        fromEpochDay: Long,
        toEpochDay: Long,
    ): List<PlanItemV2Entity>

    @Query(
        """
        SELECT * FROM zj_plan_v2
        WHERE targetId = :targetId
        ORDER BY planDateEpochDay, startMinute, sortKey, id
        """,
    )
    suspend fun planForTarget(targetId: String): List<PlanItemV2Entity>

    @Query(
        """
        SELECT * FROM zj_plan_v2
        WHERE planDateEpochDay = :planDateEpochDay
        ORDER BY targetId, startMinute, sortKey, id
        """,
    )
    suspend fun planForDate(planDateEpochDay: Long): List<PlanItemV2Entity>

    @Query(
        """
        SELECT * FROM zj_plan_v2
        WHERE planDateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        ORDER BY planDateEpochDay, targetId, startMinute, sortKey, id
        """,
    )
    suspend fun planForRange(fromEpochDay: Long, toEpochDay: Long): List<PlanItemV2Entity>

    @Query("SELECT * FROM zj_plan_v2 WHERE id = :id LIMIT 1")
    suspend fun planById(id: String): PlanItemV2Entity?

    @Query("DELETE FROM zj_plan_v2 WHERE id = :id")
    suspend fun deleteById(id: String): Int

    /** 批量删除；仓储保存时只传入已经过滤过的 AUTO 未锁定未完成 stale id。 */
    @Query("DELETE FROM zj_plan_v2 WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>): Int

    @Query("DELETE FROM zj_plan_v2 WHERE targetId = :targetId")
    suspend fun deleteForTarget(targetId: String): Int

    @Query("SELECT * FROM zj_plan_v2 ORDER BY planDateEpochDay, targetId, startMinute, sortKey, id")
    suspend fun allForExport(): List<PlanItemV2Entity>

    @Query("DELETE FROM zj_plan_v2")
    suspend fun clear()

    // ---- overrides ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOverride(record: PlanOverrideEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOverrides(records: List<PlanOverrideEntity>): List<Long>

    @Query(
        """
        SELECT * FROM zj_plan_overrides
        WHERE targetId = :targetId
        ORDER BY sequence, rowId
        """,
    )
    suspend fun overridesForTarget(targetId: String): List<PlanOverrideEntity>

    @Query(
        """
        SELECT * FROM zj_plan_overrides
        WHERE targetId = :targetId AND sourceId = :sourceId
        ORDER BY sequence, rowId
        """,
    )
    suspend fun overridesForSource(targetId: String, sourceId: String): List<PlanOverrideEntity>

    @Query(
        """
        SELECT * FROM zj_plan_overrides
        WHERE targetId IN (:targetIds)
        ORDER BY targetId, sequence, rowId
        """,
    )
    suspend fun overridesForTargets(targetIds: List<String>): List<PlanOverrideEntity>

    @Query("SELECT * FROM zj_plan_overrides WHERE undoneAt IS NULL ORDER BY targetId, sequence")
    suspend fun activeOverrides(): List<PlanOverrideEntity>

    @Query("SELECT * FROM zj_plan_overrides WHERE rowId = :rowId LIMIT 1")
    suspend fun overrideById(rowId: Long): PlanOverrideEntity?

    @Query("UPDATE zj_plan_overrides SET undoneAt = :undoneAt WHERE rowId = :rowId")
    suspend fun markOverrideUndone(rowId: Long, undoneAt: Long): Int

    @Query("DELETE FROM zj_plan_overrides WHERE rowId = :rowId")
    suspend fun deleteOverride(rowId: Long): Int

    @Query("DELETE FROM zj_plan_overrides WHERE targetId = :targetId")
    suspend fun deleteOverridesForTarget(targetId: String): Int

    @Query("DELETE FROM zj_plan_overrides")
    suspend fun clearOverrides()
}
