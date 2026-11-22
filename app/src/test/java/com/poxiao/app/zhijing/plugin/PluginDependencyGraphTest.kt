package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PluginDependencyGraphTest {

    private class GraphPlugin(
        override val id: String,
        override val dependencies: Set<String>,
    ) : ZhijingPlugin {
        override val version: String = "test"
        override suspend fun initialize(context: ZhijingPluginContext) = Unit
        override fun dispose() = Unit
    }

    @Test
    fun `default graph is acyclic and respects feature ordering`() {
        val registry = ZhijingPluginRegistry()
        for (id in ZhijingPluginIds.all) {
            registry.register(
                GraphPlugin(
                    id = id,
                    dependencies = ZhijingPluginIds.dependencies.getValue(id),
                ),
            )
        }

        val order = registry.startupOrder()

        assertEquals(ZhijingPluginIds.all.toSet(), order.toSet())
        assertTrue(order.indexOf(ZhijingPluginIds.MEMORY) < order.indexOf(ZhijingPluginIds.PLAN))
        assertTrue(order.indexOf(ZhijingPluginIds.CLASS) < order.indexOf(ZhijingPluginIds.PLAN))
        assertTrue(order.indexOf(ZhijingPluginIds.PLAN) < order.indexOf(ZhijingPluginIds.INTEGRATION))
        assertTrue(order.indexOf(ZhijingPluginIds.PAPER) < order.indexOf(ZhijingPluginIds.INTEGRATION))
        assertTrue(order.indexOf(ZhijingPluginIds.SPIRIT) < order.indexOf(ZhijingPluginIds.INTEGRATION))
        assertTrue(order.indexOf(ZhijingPluginIds.INTEGRATION) < order.indexOf(ZhijingPluginIds.PLATFORM))
    }

    @Test
    fun `plugin api has no android or concrete service imports`() {
        val apiRoot = pluginRoot()?.resolve("api") ?: File("")
        assumeTrue("plugin api source dir not found", apiRoot.isDirectory)
        val forbidden = listOf(
            "android.",
            "androidx.",
            "com.poxiao.app.zhijing.data",
            "com.poxiao.app.zhijing.domain.service",
            "com.poxiao.app.zhijing.ui",
            "com.poxiao.app.zhijing.integration",
            "com.poxiao.app.zhijing.plugin.adapters",
            "com.poxiao.app.zhijing.plugin.host",
        )
        assertNoImport(apiRoot, forbidden)
    }

    @Test
    fun `plugin sources do not import compose or zhijing ui`() {
        val root = pluginRoot() ?: File("")
        assumeTrue("plugin source dir not found", root.isDirectory)
        assertNoImport(
            root,
            listOf(
                "androidx.compose",
                "com.poxiao.app.zhijing.ui",
                "com.poxiao.app.notes",
            ),
        )
    }

    private fun assertNoImport(root: File, forbidden: List<String>) {
        val violations = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines(Charsets.UTF_8)
                    .asSequence()
                    .filter { it.trimStart().startsWith("import ") }
                    .filter { line -> forbidden.any(line::contains) }
                    .map { "${file.name}: ${it.trim()}" }
            }
            .toList()
        assertTrue("forbidden imports: $violations", violations.isEmpty())
    }

    private fun pluginRoot(): File? {
        val workingDirPath: String = System.getProperty("user.dir") ?: "."
        val workingDir = File(workingDirPath).absoluteFile
        val relative = "src/main/java/com/poxiao/app/zhijing/plugin"
        var cursor: File? = workingDir
        while (cursor != null) {
            val direct = cursor.resolve(relative)
            if (direct.isDirectory) return direct
            val nested = cursor.resolve("app").resolve(relative)
            if (nested.isDirectory) return nested
            cursor = cursor.parentFile
        }
        return null
    }
}
