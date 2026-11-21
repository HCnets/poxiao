package com.poxiao.app.ui.unified

import android.content.Context
import com.poxiao.app.ui.reactor.SnapshotChangeDomain
import com.poxiao.app.ui.reactor.SnapshotDelta
import com.poxiao.app.ui.reactor.SnapshotLoadMode

/**
 * 统一快照加载器接口。
 *
 * 设计意图：
 * - 为 [UnifiedSnapshotLoader] 的当前全量加载实现提供接口抽象
 * - 支持增量/全量双模式加载（v1.26.0 Flux）
 * - 调用方（HomeStateAssembler、WorkflowCenterScreen 等）通过接口调用
 */
internal interface SnapshotProvider {
    /**
     * 加载统一快照。
     *
     * @param forceRefresh true 时跳过 TTL 缓存直接加载新数据；
     *   false 时允许命中缓存（普通 recomposition 场景）
     */
    fun load(context: Context, forceRefresh: Boolean = false): UnifiedDomainSnapshot

    /**
     * Delta 感知加载入口（v1.26.0 Flux）。
     *
     * - [SnapshotDelta.isIncremental] 为 true 时尝试增量加载
     * - 增量条件不满足时自动回退到全量
     * - [SnapshotDelta.isFullReload] 为 true 时直接走全量
     *
     * @param delta 本次快照变化描述
     * @param forceRefresh true 时跳过 TTL 缓存
     */
    fun loadWithDelta(context: Context, delta: SnapshotDelta, forceRefresh: Boolean = false): UnifiedDomainSnapshot
}

/**
 * 带 TTL 缓存的快照加载器，支持增量/全量双模式。
 *
 * 缓存策略：
 * - TTL：500ms
 * - 缓存命中：forceRefresh=false 且距上次加载 < 500ms 时直接返回缓存
 * - 缓存失效：距上次加载 >= 500ms，或 forceRefresh=true
 *
 * 增量/全量策略（v1.26.0 Flux）：
 * - [SnapshotLoadMode.Full]：从所有 Store/SP 重新读取全部数据
 * - [SnapshotLoadMode.Incremental]：只重读变化域数据，合并到已有缓存快照
 * - 回退边界：当 delta 包含未支持增量的域、或无安全 base 快照时，回退到全量
 *
 * 线程安全：
 * - 使用单个不可变缓存对象 [CacheEntry] 通过 @Volatile 发布
 */
internal object UnifiedSnapshotLoader : SnapshotProvider {

    private const val TTL_MS = 500L

    /**
     * 当前阶段支持增量读取的域集合。
     * 不在此集合中的域发生变化时，回退到全量加载。
     */
    private val INCREMENTAL_SUPPORTED_DOMAINS = setOf(
        SnapshotChangeDomain.Todo,
        SnapshotChangeDomain.Focus,
        SnapshotChangeDomain.Review,
        SnapshotChangeDomain.Workflow,
        SnapshotChangeDomain.Vocab,
        SnapshotChangeDomain.Schedule,
    )

    /**
     * 不可变缓存条目：snapshot 和 timestamp 原子发布。
     */
    private data class CacheEntry(
        val snapshot: UnifiedDomainSnapshot,
        val cachedAt: Long,
    )

    @Volatile
    private var cacheEntry: CacheEntry? = null

    override fun load(context: Context, forceRefresh: Boolean): UnifiedDomainSnapshot {
        if (!forceRefresh) {
            val entry = cacheEntry
            if (entry != null && (System.currentTimeMillis() - entry.cachedAt) < TTL_MS) {
                return entry.snapshot
            }
        }
        return loadFresh(context)
    }

    /**
     * Delta 感知加载入口。
     *
     * 增量路径条件（全部满足时才走增量）：
     * 1. forceRefresh == false
     * 2. delta.isIncremental == true
     * 3. 存在可用的 base 快照（缓存中）
     * 4. delta.changedDomains 全部落在 [INCREMENTAL_SUPPORTED_DOMAINS] 内
     *
     * 任一条件不满足 → 回退到全量。
     */
    override fun loadWithDelta(context: Context, delta: SnapshotDelta, forceRefresh: Boolean): UnifiedDomainSnapshot {
        // 条件 1/2：forceRefresh 或 Full 模式 → 全量
        if (forceRefresh || delta.isFullReload) {
            return loadFresh(context)
        }

        // 条件 3：无 base 快照 → 全量
        val baseEntry = cacheEntry
        if (baseEntry == null) {
            return loadFresh(context)
        }

        // 条件 4：包含未支持域 → 全量
        val unsupportedDomains = delta.changedDomains - INCREMENTAL_SUPPORTED_DOMAINS
        if (unsupportedDomains.isNotEmpty()) {
            if (com.poxiao.app.BuildConfig.DEBUG) {
                android.util.Log.d(
                    "UnifiedSnapshotLoader",
                    "增量回退到全量：包含未支持域 ${unsupportedDomains.joinToString { it.name }}"
                )
            }
            return loadFresh(context)
        }

        // 所有条件满足 → 增量读取变化域，合并到 base 快照
        // 异常兜底：增量读取任一域失败时，回退到全量
        return runCatching {
            loadIncremental(context, baseEntry.snapshot, delta)
        }.getOrElse { error ->
            if (com.poxiao.app.BuildConfig.DEBUG) {
                android.util.Log.w(
                    "UnifiedSnapshotLoader",
                    "增量读取异常，回退到全量：${delta.description} | ${error.message}"
                )
            }
            loadFresh(context)
        }
    }

    /**
     * 增量加载：只重读变化域数据，合并到 base 快照。
     * 未变化域直接复用 base 快照中的旧值。
     */
    private fun loadIncremental(
        context: Context,
        base: UnifiedDomainSnapshot,
        delta: SnapshotDelta,
    ): UnifiedDomainSnapshot {
        return com.poxiao.app.ui.reactor.ReactorProfiler.measure("UnifiedSnapshotLoader.loadIncremental") {
            val changedDomains = delta.changedDomains

            // 只重读变化域
            val todoTasks = if (SnapshotChangeDomain.Todo in changedDomains) {
                val todoPrefs = context.getSharedPreferences("todo_board", Context.MODE_PRIVATE)
                com.poxiao.app.ui.loadTodoTasks(todoPrefs)
            } else {
                base.todoTasks
            }

            val focusRecords = if (SnapshotChangeDomain.Focus in changedDomains) {
                val focusPrefs = context.getSharedPreferences("focus_records", Context.MODE_PRIVATE)
                com.poxiao.app.ui.loadFocusRecords(focusPrefs)
            } else {
                base.focusRecords
            }

            val reviewItems = if (SnapshotChangeDomain.Review in changedDomains) {
                val reviewStore = com.poxiao.app.review.ReviewPlannerStore(context)
                reviewStore.loadItems()
            } else {
                base.reviewItems
            }

            val activeWorkflows: List<com.poxiao.app.ui.workflow.WorkflowExecution>
            val historyWorkflows: List<com.poxiao.app.ui.workflow.WorkflowExecution>
            if (SnapshotChangeDomain.Workflow in changedDomains) {
                val workflowStore = com.poxiao.app.ui.workflow.WorkflowExecutionStore.getInstance(context)
                activeWorkflows = workflowStore.activeWorkflows
                historyWorkflows = workflowStore.historyWorkflows
            } else {
                activeWorkflows = base.activeWorkflows
                historyWorkflows = base.historyWorkflows
            }

            // Vocab 域：基于 VocabStore.stats() 增量读取
            // 只更新 learnedVocabCount / vocabStreakDays（当前快照承载范围）
            // 不扩展 customWords（当前快照不承载）
            val learnedVocabCount: Int
            val vocabStreakDays: Int
            if (SnapshotChangeDomain.Vocab in changedDomains) {
                val vocabStore = com.poxiao.app.ui.vocab.VocabStore.getInstance(
                    context.getSharedPreferences("vocab_store", Context.MODE_PRIVATE)
                )
                val vocabStats = vocabStore.stats()
                learnedVocabCount = vocabStats.learnedWords
                vocabStreakDays = vocabStats.streakDays
            } else {
                learnedVocabCount = base.learnedVocabCount
                vocabStreakDays = base.vocabStreakDays
            }

            // Schedule 域：基于 loadPrimaryScheduleEvents 增量读取
            // 只更新 scheduleEvents（S1/S2/S3 额外事件写入点对应字段）
            // 不动 scheduleJson / AcademicUiState（S4 网络缓存同步暂不纳入）
            val scheduleEvents: List<com.poxiao.app.ui.ScheduleExtraEvent>
            if (SnapshotChangeDomain.Schedule in changedDomains) {
                val scheduleAuthPrefs = context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE)
                val scheduleCachePrefs = context.getSharedPreferences("schedule_cache", Context.MODE_PRIVATE)
                scheduleEvents = com.poxiao.app.ui.loadPrimaryScheduleEvents(scheduleAuthPrefs, scheduleCachePrefs)
            } else {
                scheduleEvents = base.scheduleEvents
            }

            // 未变化域直接复用 base
            val scheduleJson = base.scheduleJson
            val gradeCacheRaw = base.gradeCacheRaw
            val noteCount = base.noteCount
            val noteCourseCount = base.noteCourseCount

            val snapshot = UnifiedDomainSnapshot(
                todoTasks = todoTasks,
                focusRecords = focusRecords,
                reviewItems = reviewItems,
                activeWorkflows = activeWorkflows,
                historyWorkflows = historyWorkflows,
                learnedVocabCount = learnedVocabCount,
                vocabStreakDays = vocabStreakDays,
                scheduleJson = scheduleJson,
                scheduleEvents = scheduleEvents,
                gradeCacheRaw = gradeCacheRaw,
                noteCount = noteCount,
                noteCourseCount = noteCourseCount,
            )

            // 原子写入缓存
            cacheEntry = CacheEntry(snapshot, System.currentTimeMillis())

            snapshot
        }
    }

    private fun loadFresh(context: Context): UnifiedDomainSnapshot {
        return com.poxiao.app.ui.reactor.ReactorProfiler.measure("UnifiedSnapshotLoader.load") {
            val todoPrefs = context.getSharedPreferences("todo_board", Context.MODE_PRIVATE)
            val focusPrefs = context.getSharedPreferences("focus_records", Context.MODE_PRIVATE)
            val reviewStore = com.poxiao.app.review.ReviewPlannerStore(context)
            val workflowStore = com.poxiao.app.ui.workflow.WorkflowExecutionStore.getInstance(context)
            val vocabStore = com.poxiao.app.ui.vocab.VocabStore.getInstance(context.getSharedPreferences("vocab_store", Context.MODE_PRIVATE))

            val todoTasks = com.poxiao.app.ui.loadTodoTasks(todoPrefs)
            val focusRecords = com.poxiao.app.ui.loadFocusRecords(focusPrefs)
            val reviewItems = reviewStore.loadItems()
            val activeWorkflows = workflowStore.activeWorkflows
            val historyWorkflows = workflowStore.historyWorkflows
            val vocabStats = vocabStore.stats()

            val scheduleRaw = context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE)
                .getString("schedule_cache_v1", "")
                .orEmpty()
                .ifBlank {
                    context.getSharedPreferences("schedule_cache", Context.MODE_PRIVATE)
                        .getString("schedule_cache_v1", "")
                        .orEmpty()
                }
            val scheduleJson = if (scheduleRaw.isBlank()) null else runCatching { org.json.JSONObject(scheduleRaw) }.getOrNull()

            val scheduleAuthPrefs = context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE)
            val scheduleCachePrefs = context.getSharedPreferences("schedule_cache", Context.MODE_PRIVATE)
            val scheduleEvents = com.poxiao.app.ui.loadPrimaryScheduleEvents(scheduleAuthPrefs, scheduleCachePrefs)

            val gradeCacheRaw = context.getSharedPreferences("campus_services_prefs", Context.MODE_PRIVATE)
                .getString("grade_cache_v1", "")
                .orEmpty()

            val noteStore = com.poxiao.app.notes.CourseNoteStore(context)
            val notes = noteStore.loadNotes()
            val noteCount = notes.size
            val noteCourseCount = notes.map { it.courseName }.distinct().size

            val snapshot = UnifiedDomainSnapshot(
                todoTasks = todoTasks,
                focusRecords = focusRecords,
                reviewItems = reviewItems,
                activeWorkflows = activeWorkflows,
                historyWorkflows = historyWorkflows,
                learnedVocabCount = vocabStats.learnedWords,
                vocabStreakDays = vocabStats.streakDays,
                scheduleJson = scheduleJson,
                scheduleEvents = scheduleEvents,
                gradeCacheRaw = gradeCacheRaw,
                noteCount = noteCount,
                noteCourseCount = noteCourseCount,
            )

            // 单次原子写入
            cacheEntry = CacheEntry(snapshot, System.currentTimeMillis())

            snapshot
        }
    }
}
