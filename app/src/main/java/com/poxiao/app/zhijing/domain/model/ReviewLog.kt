package com.poxiao.app.zhijing.domain.model

/**
 * 记忆卡所处阶段。
 *
 * 本产品不内置分钟级 learning steps，因此实际只会产生 NEW / REVIEW /
 * RELEARNING 三种；LEARNING 预留给后续接入学习步骤时使用。
 * 以 [wireName] 落库，避免枚举顺序变化破坏老数据。
 */
enum class CardPhase(val wireName: String) {
    NEW("new"),
    LEARNING("learning"),
    REVIEW("review"),
    RELEARNING("relearning"),
    ;

    companion object {
        fun fromWire(value: String): CardPhase =
            values().firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: REVIEW
    }
}

/**
 * 只追加的复习日志。
 *
 * 它是知径记忆引擎的"事实源"：
 * - 每次作答追加一条，绝不 update / delete 单条；
 * - 即使 MemoryState 丢失或损坏，也能按 reviewedAt 重放出稳定度/难度/到期时间；
 * - 字段同时记录复习前后状态，便于审计、拟合参数、复现实验。
 *
 * 与 py-fsrs 的 ReviewLog 相比，多存了 before/after 与调度器版本，
 * 因为工业系统必须能回答"这条状态是谁、在什么参数下算出来的"。
 */
data class ReviewLog(
    val id: String,
    val cardId: String,
    /** 1=Again，2=Hard，3=Good，4=Easy。 */
    val rating: Int,
    val stateBefore: CardPhase,
    val stabilityBefore: Double,
    val difficultyBefore: Double,
    /** 距上次复习的实际天数；首次复习为 0。 */
    val elapsedDays: Double,
    /** 本次复习后安排的下次间隔（天）。 */
    val scheduledDays: Int,
    val stateAfter: CardPhase,
    val stabilityAfter: Double,
    val difficultyAfter: Double,
    val schedulerVersion: String,
    val reviewedAt: Long,
    val latencyMs: Long = 0,
    /** 是否在 24 小时内重复复习。 */
    val sameDay: Boolean = false,
) {
    init {
        require(id.isNotBlank()) { "review log id must not be blank" }
        require(cardId.isNotBlank()) { "cardId must not be blank" }
        require(rating in 1..4) { "rating must be 1..4" }
        require(stabilityBefore >= 0.0) { "stabilityBefore must be >= 0" }
        require(stabilityAfter >= 0.0) { "stabilityAfter must be >= 0" }
        require(difficultyBefore in 0.0..10.0) { "difficultyBefore must be 0..10" }
        require(difficultyAfter in 0.0..10.0) { "difficultyAfter must be 0..10" }
        require(elapsedDays >= 0.0) { "elapsedDays must be >= 0" }
        require(scheduledDays >= 0) { "scheduledDays must be >= 0" }
        require(schedulerVersion.isNotBlank()) { "schedulerVersion must not be blank" }
        require(latencyMs >= 0) { "latencyMs must be >= 0" }
    }
}

/** 由日志重放得到的纯记忆状态（不含掌握度等产品层指标）。 */
data class CardState(
    val cardId: String,
    val stability: Double,
    val difficulty: Double,
    val dueAt: Long,
    val lastReviewAt: Long?,
    val reps: Int,
    val lapses: Int,
    val schedulerVersion: String,
) {
    init {
        require(cardId.isNotBlank()) { "cardId must not be blank" }
        require(stability >= 0.0) { "stability must be >= 0" }
        require(difficulty in 0.0..10.0) { "difficulty must be 0..10" }
        require(reps >= 0) { "reps must be >= 0" }
        require(lapses >= 0) { "lapses must be >= 0" }
        require(schedulerVersion.isNotBlank()) { "schedulerVersion must not be blank" }
    }

    /** 还没有任何复习记录时的新卡状态。 */
    companion object {
        fun empty(cardId: String): CardState = CardState(
            cardId = cardId,
            stability = 0.0,
            difficulty = 0.0,
            dueAt = 0L,
            lastReviewAt = null,
            reps = 0,
            lapses = 0,
            schedulerVersion = "fsrs6-v1",
        )
    }

    /**
     * 转回领域 MemoryState；新卡（reps=0）没有可持久化的记忆状态，返回 null。
     * 掌握度不在日志里，调用方需自行传入或保持默认 0。
     */
    fun toMemoryState(mastery: Double = 0.0, updatedAt: Long = lastReviewAt ?: dueAt): MemoryState? {
        if (reps <= 0) return null
        return MemoryState(
            cardId = cardId,
            stability = stability,
            difficulty = difficulty.coerceIn(1.0, 10.0),
            dueAt = dueAt,
            lastReviewAt = lastReviewAt,
            reps = reps,
            lapses = lapses,
            mastery = mastery.coerceIn(0.0, 1.0),
            updatedAt = updatedAt,
            schedulerVersion = schedulerVersion,
        )
    }
}

fun MemoryState.toCardState(): CardState = CardState(
    cardId = cardId,
    stability = stability,
    difficulty = difficulty,
    dueAt = dueAt,
    lastReviewAt = lastReviewAt,
    reps = reps,
    lapses = lapses,
    schedulerVersion = schedulerVersion,
)

/**
 * 日志存储端口。
 *
 * 领域服务只依赖这个接口，Room 实现在 data 层（RoomReviewLogStore）。
 * 单测用 [InMemoryReviewLogStore]，生产注入 Room 实现。
 */
interface ReviewLogStore {
    /** 只追加；同一 id 重复写入必须失败，防止重试造成双写。 */
    suspend fun append(log: ReviewLog)
    suspend fun byCard(cardId: String): List<ReviewLog>
    suspend fun all(): List<ReviewLog>
    suspend fun clear()
}

/** 默认的进程内日志存储，用于单测与未接 Room 的临时运行。 */
class InMemoryReviewLogStore : ReviewLogStore {

    private val logs: MutableList<ReviewLog> = mutableListOf()

    override suspend fun append(log: ReviewLog) {
        synchronized(logs) {
            require(logs.none { it.id == log.id }) { "duplicate review log id: ${log.id}" }
            logs += log
        }
    }

    override suspend fun byCard(cardId: String): List<ReviewLog> = synchronized(logs) {
        // 稳定排序：同一毫秒的多条日志保持追加顺序，避免 UUID 随机序影响重放。
        logs.filter { it.cardId == cardId }.sortedBy { it.reviewedAt }
    }

    override suspend fun all(): List<ReviewLog> = synchronized(logs) {
        logs.sortedBy { it.reviewedAt }
    }

    override suspend fun clear() {
        synchronized(logs) { logs.clear() }
    }
}
