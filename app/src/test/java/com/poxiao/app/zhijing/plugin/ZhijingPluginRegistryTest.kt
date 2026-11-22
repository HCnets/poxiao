package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginException
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginRegistry
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginState
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ZhijingPluginRegistryTest {

    private class FakePlugin(
        override val id: String,
        override val dependencies: Set<String> = emptySet(),
        private val events: MutableList<String> = mutableListOf(),
        private val initCounter: AtomicInteger? = null,
        var failInit: Boolean = false,
    ) : ZhijingPlugin {

        override val version: String = "test-1.0"

        override suspend fun initialize(context: ZhijingPluginContext) {
            events += "init:$id"
            initCounter?.incrementAndGet()
            if (failInit) throw IllegalStateException("boom")
        }

        override fun dispose() {
            events += "dispose:$id"
        }
    }

    @Test
    fun `duplicate id is rejected and the first plugin is kept`() {
        val registry = ZhijingPluginRegistry()
        val first = FakePlugin("same")
        val second = FakePlugin("same")

        registry.register(first)

        assertThrows(IllegalArgumentException::class.java) {
            registry.register(second)
        }
        assertSame(first, registry.get("same"))
        assertEquals(1, registry.size())
    }

    @Test
    fun `start initializes transitive dependencies before the requested plugin`() = runBlocking {
        val events = mutableListOf<String>()
        val registry = ZhijingPluginRegistry()
            .register(FakePlugin("c", events = events))
            .register(FakePlugin("b", dependencies = setOf("c"), events = events))
            .register(FakePlugin("a", dependencies = setOf("b"), events = events))

        registry.start("a")

        assertEquals(listOf("init:c", "init:b", "init:a"), events)
        assertTrue(registry.isStarted("a"))
        assertTrue(registry.isStarted("b"))
        assertTrue(registry.isStarted("c"))
    }

    @Test
    fun `start is idempotent`() = runBlocking {
        val counter = AtomicInteger(0)
        val registry = ZhijingPluginRegistry()
            .register(FakePlugin("a", initCounter = counter))

        registry.start("a")
        registry.start("a")

        assertEquals(1, counter.get())
    }

    @Test
    fun `concurrent start initializes a plugin exactly once`() = runBlocking {
        val counter = AtomicInteger(0)
        val registry = ZhijingPluginRegistry()
            .register(FakePlugin("a", initCounter = counter))

        (1..32).map {
            async(Dispatchers.Default) { registry.start("a") }
        }.awaitAll()

        assertEquals(1, counter.get())
        assertEquals(ZhijingPluginState.STARTED, registry.state("a"))
    }

    @Test
    fun `stop disposes dependents before their dependency`() = runBlocking {
        val events = mutableListOf<String>()
        val registry = ZhijingPluginRegistry()
            .register(FakePlugin("base", events = events))
            .register(FakePlugin("app", dependencies = setOf("base"), events = events))

        registry.start("app")
        events.clear()
        registry.stop("base")

        assertEquals(listOf("dispose:app", "dispose:base"), events)
        assertFalse(registry.isStarted("app"))
        assertFalse(registry.isStarted("base"))
    }

    @Test
    fun `missing dependency is reported at start time`() {
        val registry = ZhijingPluginRegistry()
            .register(FakePlugin("app", dependencies = setOf("missing")))

        val error = assertThrows(ZhijingPluginException::class.java) {
            runBlocking { registry.start("app") }
        }

        assertTrue(error.message.orEmpty().contains("missing"))
        assertEquals(ZhijingPluginState.REGISTERED, registry.state("app"))
    }

    @Test
    fun `cycle is detected`() {
        val registry = ZhijingPluginRegistry()
            .register(FakePlugin("a", dependencies = setOf("b")))
            .register(FakePlugin("b", dependencies = setOf("a")))

        val error = assertThrows(ZhijingPluginException::class.java) {
            registry.startupOrder()
        }

        assertTrue(error.message.orEmpty().contains("循环依赖"))
    }

    @Test
    fun `failed plugin can be retried`() = runBlocking {
        val counter = AtomicInteger(0)
        val plugin = FakePlugin("flaky", initCounter = counter, failInit = true)
        val registry = ZhijingPluginRegistry().register(plugin)

        assertThrows(ZhijingPluginException::class.java) {
            runBlocking { registry.start("flaky") }
        }
        assertEquals(ZhijingPluginState.FAILED, registry.state("flaky"))

        plugin.failInit = false
        registry.start("flaky")

        assertEquals(ZhijingPluginState.STARTED, registry.state("flaky"))
        assertEquals(2, counter.get())
    }

    @Test
    fun `stopAll disposes in reverse dependency order`() = runBlocking {
        val events = mutableListOf<String>()
        val registry = ZhijingPluginRegistry()
            .register(FakePlugin("c", events = events))
            .register(FakePlugin("b", dependencies = setOf("c"), events = events))
            .register(FakePlugin("a", dependencies = setOf("b"), events = events))

        registry.startAll()
        events.clear()
        registry.stopAll()

        assertEquals(listOf("dispose:a", "dispose:b", "dispose:c"), events)
    }
}
