package com.poxiao.app.zhijing.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.poxiao.app.zhijing.data.local.entity.ReviewLogEntity
import com.poxiao.app.zhijing.domain.model.CardPhase
import com.poxiao.app.zhijing.domain.model.ReviewLog
import com.poxiao.app.zhijing.domain.model.ReviewLogStore

/**
 * ReviewLog 的 Room DAO。
 *
 * 只暴露 append / 查询 / 整表清空：
 * - 不做 update：日志是事实源，篡改会让重放结果不可信；
 * - 不做单条 delete：需要撤销时追加一条补偿日志，而不是抹掉历史。
 */
@Dao
interface ReviewLogDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(log: ReviewLogEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(logs: List<ReviewLogEntity>)

    @Query("SELECT * FROM zj_review_logs WHERE cardId = :cardId ORDER BY reviewedAt, rowid")
    suspend fun byCard(cardId: String): List<ReviewLogEntity>

    @Query("SELECT * FROM zj_review_logs ORDER BY reviewedAt, rowid")
    suspend fun all(): List<ReviewLogEntity>

    @Query("SELECT COUNT(*) FROM zj_review_logs")
    suspend fun count(): Int

    @Query("DELETE FROM zj_review_logs")
    suspend fun clear()
}

/**
 * 把 [ReviewLogDao] 适配成领域层的 [ReviewLogStore]。
 *
 * 生产装配：
 * ```
 * val db = ZhijingDatabase.get(context)
 * ZhijingService(
 *     repo = RoomZhijingRepository(db),
 *     reviewLogStore = RoomReviewLogStore(db.reviewLogDao()),
 * )
 * ```
 */
class RoomReviewLogStore(
    private val dao: ReviewLogDao,
) : ReviewLogStore {

    override suspend fun append(log: ReviewLog) {
        dao.insert(log.toEntity())
    }

    override suspend fun byCard(cardId: String): List<ReviewLog> =
        dao.byCard(cardId).map { it.toDomain() }

    override suspend fun all(): List<ReviewLog> = dao.all().map { it.toDomain() }

    override suspend fun clear() {
        dao.clear()
    }
}

internal fun ReviewLog.toEntity(): ReviewLogEntity = ReviewLogEntity(
    id = id,
    cardId = cardId,
    rating = rating,
    stateBefore = stateBefore.wireName,
    stabilityBefore = stabilityBefore,
    difficultyBefore = difficultyBefore,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    stateAfter = stateAfter.wireName,
    stabilityAfter = stabilityAfter,
    difficultyAfter = difficultyAfter,
    schedulerVersion = schedulerVersion,
    reviewedAt = reviewedAt,
    latencyMs = latencyMs,
    sameDay = sameDay,
)

internal fun ReviewLogEntity.toDomain(): ReviewLog = ReviewLog(
    id = id,
    cardId = cardId,
    rating = rating,
    stateBefore = CardPhase.fromWire(stateBefore),
    stabilityBefore = stabilityBefore,
    difficultyBefore = difficultyBefore,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    stateAfter = CardPhase.fromWire(stateAfter),
    stabilityAfter = stabilityAfter,
    difficultyAfter = difficultyAfter,
    schedulerVersion = schedulerVersion,
    reviewedAt = reviewedAt,
    latencyMs = latencyMs,
    sameDay = sameDay,
)
