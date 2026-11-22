package com.poxiao.app.zhijing.plugin.api

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 线程安全的插件注册表。
 *
 * 并发模型：
 * - 注册/读取用 [registryLock] 保护，可被任意线程调用；
 * - 生命周期迁移用 [lifecycleLock]（协程 Mutex）串行化，避免并发 start 重复初始化；
 * - 插件状态是 volatile 的，get/state 读取无需加生命周期锁。
 *
 * 顺序规则：
 * - `start(id)` 会先初始化它的全部传递依赖；
 * - `startAll()` 按依赖拓扑序初始化；
 * - `stop(id)` 会先停止"依赖 id 的已启动插件"，再停止 id，避免下游先失去上游；
 * - 缺失依赖、重复 id、循环依赖都抛 [ZhijingPluginException] / [IllegalArgumentException]。
 *
 * 插件不得在 [ZhijingPlugin.initialize] 中回调 Registry 的 start/stop，
 * 否则会等待同一把 [lifecycleLock] 造成死锁。
 */
class ZhijingPluginRegistry(
    private val context: ZhijingPluginContext = ZhijingPluginContext(),
) {

    private class Entry(
        val plugin: ZhijingPlugin,
        @Volatile var state: ZhijingPluginState = ZhijingPluginState.REGISTERED,
    )

    private val registryLock = Any()
    private val lifecycleLock = Mutex()
    private val entries = LinkedHashMap<String, Entry>()

    // ---------------------------------------------------------------------
    // Registration / lookup
    // ---------------------------------------------------------------------

    /** 注册插件；重复 id 直接失败，且保留先注册的实例。返回 this 便于链式调用。 */
    fun register(plugin: ZhijingPlugin): ZhijingPluginRegistry {
        val id = plugin.id
        require(id.isNotBlank()) { "plugin id must not be blank" }
        synchronized(registryLock) {
            if (entries.containsKey(id)) {
                throw IllegalArgumentException("插件 id 重复: $id")
            }
            entries[id] = Entry(plugin)
        }
        return this
    }

    fun get(id: String): ZhijingPlugin? = synchronized(registryLock) {
        entries[id]?.plugin
    }

    /** 按类型取出插件；类型不匹配视作未注册。 */
    inline fun <reified T : ZhijingPlugin> getAs(id: String): T? = get(id) as? T

    /** 宿主使用：按门面/插件类型取出实例；缺失或类型不符时给出可读错误。 */
    inline fun <reified T : Any> requirePlugin(id: String): T =
        get(id) as? T ?: throw ZhijingPluginException("插件未注册或类型不匹配: $id")

    fun state(id: String): ZhijingPluginState? = synchronized(registryLock) {
        entries[id]?.state
    }

    fun isStarted(id: String): Boolean = state(id) == ZhijingPluginState.STARTED

    fun ids(): List<String> = synchronized(registryLock) { entries.keys.toList() }

    fun size(): Int = synchronized(registryLock) { entries.size }

    fun dependenciesOf(id: String): Set<String> = synchronized(registryLock) {
        entries[id]?.plugin?.dependencies.orEmpty()
    }

    /** 返回 [ids] 的传递闭包按依赖优先的拓扑序；用于排查默认装配顺序。 */
    fun startupOrder(ids: Collection<String> = ids()): List<String> = synchronized(registryLock) {
        resolveOrder(ids, entries)
    }

    // ---------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------

    /**
     * 启动单个插件及其传递依赖。
     *
     * 已启动的插件会跳过；FAILED / STOPPED 会重新 initialize。
     */
    suspend fun start(id: String) {
        lifecycleLock.withLock {
            startLocked(listOf(id))
        }
    }

    /** 按拓扑序启动全部已注册插件。 */
    suspend fun startAll() {
        lifecycleLock.withLock {
            startLocked(ids())
        }
    }

    /**
     * 停止单个插件。
     *
     * 先按反向拓扑序停止所有"直接或间接依赖 id"的已启动插件，再停止 id，
     * 因此不会留下依赖一个已 dispose 插件的下游。
     */
    suspend fun stop(id: String) {
        lifecycleLock.withLock {
            stopLocked(id)
        }
    }

    /** 按启动顺序的反向停止全部插件。 */
    suspend fun stopAll() {
        lifecycleLock.withLock {
            val snapshot = snapshotEntries()
            val order = resolveOrder(snapshot.keys, snapshot)
            disposeInOrder(order.asReversed(), snapshot)
        }
    }

    /** 先 stop 再 start；用于配置变更或故障恢复。 */
    suspend fun restart(id: String) {
        lifecycleLock.withLock {
            stopLocked(id)
            startLocked(listOf(id))
        }
    }

    // ---------------------------------------------------------------------
    // Internal lifecycle
    // ---------------------------------------------------------------------

    private suspend fun startLocked(requested: Collection<String>) {
        val snapshot = snapshotEntries()
        val order = resolveOrder(requested, snapshot)
        for (id in order) {
            val entry = snapshot[id] ?: throw ZhijingPluginException("插件未注册: $id")
            if (entry.state == ZhijingPluginState.STARTED) continue
            entry.state = ZhijingPluginState.STARTING
            try {
                entry.plugin.initialize(context)
                entry.state = ZhijingPluginState.STARTED
            } catch (error: Throwable) {
                entry.state = ZhijingPluginState.FAILED
                throw ZhijingPluginException(
                    "插件初始化失败: $id (${entry.plugin.version})",
                    error,
                )
            }
        }
    }

    private fun stopLocked(id: String) {
        val snapshot = snapshotEntries()
        if (!snapshot.containsKey(id)) {
            throw ZhijingPluginException("插件未注册: $id")
        }
        val toStop = LinkedHashSet<String>()
        toStop += id
        for ((candidateId, entry) in snapshot) {
            if (entry.state == ZhijingPluginState.STARTED &&
                dependsTransitively(candidateId, id, snapshot, mutableSetOf())
            ) {
                toStop += candidateId
            }
        }
        val order = resolveOrder(toStop, snapshot).filter { it in toStop }
        disposeInOrder(order.asReversed(), snapshot)
    }

    private fun disposeInOrder(order: List<String>, snapshot: Map<String, Entry>) {
        var firstFailure: Throwable? = null
        for (id in order) {
            val entry = snapshot[id] ?: continue
            if (entry.state != ZhijingPluginState.STARTED &&
                entry.state != ZhijingPluginState.FAILED
            ) {
                continue
            }
            entry.state = ZhijingPluginState.STOPPING
            try {
                entry.plugin.dispose()
            } catch (error: Throwable) {
                if (firstFailure == null) firstFailure = error
            } finally {
                entry.state = ZhijingPluginState.STOPPED
            }
        }
        if (firstFailure != null) {
            throw ZhijingPluginException("插件停止时发生异常", firstFailure)
        }
    }

    /** 判断 [candidate] 是否直接或间接依赖 [ancestor]。 */
    private fun dependsTransitively(
        candidate: String,
        ancestor: String,
        snapshot: Map<String, Entry>,
        visited: MutableSet<String>,
    ): Boolean {
        if (!visited.add(candidate)) return false
        val deps = snapshot[candidate]?.plugin?.dependencies.orEmpty()
        if (ancestor in deps) return true
        return deps.any { dependsTransitively(it, ancestor, snapshot, visited) }
    }

    private fun snapshotEntries(): Map<String, Entry> = synchronized(registryLock) {
        LinkedHashMap(entries)
    }

    /**
     * DFS 拓扑排序，依赖先行。
     *
     * 显式校验缺失依赖和环，错误信息包含依赖链，便于启动失败时定位。
     */
    private fun resolveOrder(
        requested: Collection<String>,
        snapshot: Map<String, Entry>,
    ): List<String> {
        val result = ArrayList<String>(snapshot.size)
        val visiting = LinkedHashSet<String>()
        val visited = HashSet<String>()

        fun visit(id: String) {
            if (id in visited) return
            val entry = snapshot[id]
                ?: throw ZhijingPluginException("插件未注册: $id")
            if (!visiting.add(id)) {
                val chain = visiting.dropWhile { it != id } + id
                throw ZhijingPluginException("检测到循环依赖: ${chain.joinToString(" -> ")}")
            }
            for (dependency in entry.plugin.dependencies) {
                if (!snapshot.containsKey(dependency)) {
                    throw ZhijingPluginException(
                        "插件 '$id' 依赖未注册的插件 '$dependency'",
                    )
                }
                visit(dependency)
            }
            visiting.remove(id)
            visited.add(id)
            result += id
        }

        requested.forEach(::visit)
        return result
    }
}

/** 插件生命周期状态。 */
enum class ZhijingPluginState {
    REGISTERED,
    STARTING,
    STARTED,
    STOPPING,
    STOPPED,
    FAILED,
}
