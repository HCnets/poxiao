package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.plugin.adapters.PlatformPluginAdapter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformPluginAdapterTest {

    @Test
    fun `info export import and reset delegate to injected dependencies`() = runBlocking {
        val repo = FakeZhijingRepository()
        repo.exportedJson = "{\"cards\":[]}"
        val service = ZhijingService(repo = repo)
        var spiritReset = false
        val adapter = PlatformPluginAdapter(
            serviceProvider = { service },
            repositoryProvider = { repo },
            spiritResetter = { spiritReset = true },
            appId = "com.poxiao.app.test",
            versionName = "2.0.0",
            versionCode = 50L,
            pluginIdsProvider = { listOf("zhijing.memory", "zhijing.paper") },
        )

        assertEquals(
            "com.poxiao.app.test",
            adapter.info().appId,
        )
        assertEquals(2, adapter.info().pluginIds.size)
        assertEquals("{\"cards\":[]}", adapter.exportJson().getOrThrow())

        adapter.importJson("{\"ok\":true}").getOrThrow()
        assertEquals("{\"ok\":true}", repo.importedJson)

        adapter.resetSpirit().getOrThrow()
        assertTrue(spiritReset)
    }

    @Test
    fun `clear learning data removes cards through service`() = runBlocking {
        val repo = FakeZhijingRepository()
        repo.upsertCards(
            listOf(
                KnowledgeCard(
                    id = "card-1",
                    noteId = "note-1",
                    courseName = "数据结构",
                    chapter = null,
                    title = "栈",
                    summary = "后进先出",
                    sourceExcerpt = "栈是后进先出的线性表",
                    sourceStart = 0,
                    sourceEnd = 6,
                ),
            ),
        )
        val service = ZhijingService(repo = repo)
        val adapter = PlatformPluginAdapter(
            serviceProvider = { service },
            repositoryProvider = { repo },
        )

        adapter.clearLearningData().getOrThrow()

        assertTrue(repo.cards.isEmpty())
        assertNotNull(adapter.info())
    }
}
