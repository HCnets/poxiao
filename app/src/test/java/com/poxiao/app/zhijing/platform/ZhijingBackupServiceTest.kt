package com.poxiao.app.zhijing.platform

import com.poxiao.app.zhijing.platform.backup.ZhijingBackupException
import com.poxiao.app.zhijing.platform.backup.ZhijingBackupJson
import com.poxiao.app.zhijing.platform.backup.ZhijingBackupService
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ZhijingBackupServiceTest {

    private val tempDirs = mutableListOf<File>()

    private val service = ZhijingBackupService(
        dataSource = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot()),
        clock = { PlatformTestFixtures.NOW },
        appVersion = "test",
        zoneId = { ZoneId.of("Asia/Shanghai") },
    )

    @After
    fun tearDown() {
        tempDirs.forEach { it.deleteRecursively() }
    }

    @Test
    fun `export then restore replaces target data and preserves all rows`() = runBlocking {
        val source = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val sourceService = ZhijingBackupService(source, clock = { PlatformTestFixtures.NOW }, appVersion = "test")
        val json = sourceService.exportJson()

        val target = InMemoryZhijingBackupDataSource()
        val targetService = ZhijingBackupService(target, clock = { PlatformTestFixtures.NOW }, appVersion = "test")
        val report = targetService.restore(json)

        assertEquals(PlatformTestFixtures.fullSnapshot(), target.current)
        assertEquals(PlatformTestFixtures.fullSnapshot().counts.total, report.restoredRows)
        assertEquals(1, target.replaceCalls)
        assertTrue(report.replacedAll)
        assertEquals(2, report.schemaVersion)
        assertEquals(PlatformTestFixtures.NOW, report.exportedAt)
        assertEquals(listOf("note-1", "note-2"), target.mainAppNotes)
    }

    @Test
    fun `empty database exports a valid empty backup and restores to empty state`() = runBlocking {
        val empty = InMemoryZhijingBackupDataSource()
        val emptyService = ZhijingBackupService(empty, clock = { PlatformTestFixtures.NOW }, appVersion = "test")
        val json = emptyService.exportJson()

        val decoded = ZhijingBackupJson.decode(json)
        assertEquals(0, decoded.snapshot.counts.total)
        assertTrue(decoded.snapshot.isEmpty())

        val populated = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val populatedService = ZhijingBackupService(populated, clock = { PlatformTestFixtures.NOW }, appVersion = "test")
        val report = populatedService.restore(json)
        assertEquals(0, report.restoredRows)
        assertTrue(populated.current.isEmpty())
    }

    @Test
    fun `corrupted json is rejected without touching the database`() = runBlocking {
        val dataSource = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val service = ZhijingBackupService(dataSource)

        val error = assertRestoreFails(service, "{\"schema\":1,")
        assertTrue(error is ZhijingBackupException.CorruptedJson)
        assertEquals(0, dataSource.replaceCalls)
        assertEquals(PlatformTestFixtures.fullSnapshot(), dataSource.current)
        assertEquals(listOf("note-1", "note-2"), dataSource.mainAppNotes)
    }

    @Test
    fun `future schema is rejected without touching the database`() = runBlocking {
        val dataSource = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val service = ZhijingBackupService(dataSource)

        val error = assertRestoreFails(
            service,
            """{"format":"zhijing-backup","schema":99,"cards":[]}""",
        )
        assertTrue(error is ZhijingBackupException.FutureSchema)
        assertEquals(0, dataSource.replaceCalls)
        assertEquals(PlatformTestFixtures.fullSnapshot(), dataSource.current)
    }

    @Test
    fun `duplicate ids are rejected before the transaction starts`() = runBlocking {
        val dataSource = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val service = ZhijingBackupService(dataSource)
        val duplicated = PlatformTestFixtures.fullSnapshot().let {
            it.copy(answers = it.answers + it.answers.first())
        }
        val json = ZhijingBackupJson.encode(duplicated, PlatformTestFixtures.NOW, "test")

        val error = assertRestoreFails(service, json)
        assertTrue(error is ZhijingBackupException.InvalidPayload)
        assertTrue(error.message!!.contains("作答记录 id 重复"))
        assertEquals(0, dataSource.replaceCalls)
        assertEquals(PlatformTestFixtures.fullSnapshot(), dataSource.current)
    }

    @Test
    fun `restoring the same backup twice is idempotent`() = runBlocking {
        val json = service.exportJson()
        val target = InMemoryZhijingBackupDataSource()
        val targetService = ZhijingBackupService(target, clock = { PlatformTestFixtures.NOW }, appVersion = "test")

        val first = targetService.restore(json)
        val second = targetService.restore(json)

        assertEquals(first.counts, second.counts)
        assertEquals(PlatformTestFixtures.fullSnapshot().counts.total, target.current.counts.total)
        assertEquals(2, target.replaceCalls)
        assertFalse(target.current.isEmpty())
    }

    @Test
    fun `v1 legacy backup restores core tables and clears v2 tables`() = runBlocking {
        val v1 = """
            {
              "schema": 1,
              "exportedAt": 1700000000000,
              "cards": [
                {
                  "id": "legacy-card",
                  "noteId": "legacy-note",
                  "courseName": "线性代数",
                  "chapter": "矩阵",
                  "title": "矩阵乘法",
                  "summary": "行乘列",
                  "sourceExcerpt": "矩阵乘法按行乘列计算。",
                  "sourceStart": 0,
                  "sourceEnd": 12,
                  "importance": 2,
                  "difficulty": 3,
                  "tagsJson": "[\"矩阵\"]",
                  "createdAt": 1600000000000
                }
              ],
              "questions": [],
              "memory": [],
              "answers": [],
              "targets": [
                {
                  "id": "legacy-target",
                  "title": "线代期末",
                  "courseName": "线性代数",
                  "examDateEpochDay": 20500,
                  "dailyMinutes": 30,
                  "createdAt": 1600000000000
                }
              ],
              "points": [],
              "plan": []
            }
        """.trimIndent()

        val target = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val targetService = ZhijingBackupService(target, clock = { PlatformTestFixtures.NOW }, appVersion = "test")
        val report = targetService.restore(v1)

        assertEquals(1, report.schemaVersion)
        assertEquals(2, report.restoredRows)
        assertEquals(1, target.current.cards.size)
        assertEquals("legacy-card", target.current.cards.first().id)
        assertEquals(1, target.current.targets.size)
        assertTrue(target.current.reviewLogs.isEmpty())
        assertTrue(target.current.planV2.isEmpty())
        assertTrue(target.current.papers.isEmpty())
        assertEquals(listOf("note-1", "note-2"), target.mainAppNotes)
    }

    @Test
    fun `delete clears all zhijing tables and leaves the main note db untouched`() = runBlocking {
        val dataSource = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val service = ZhijingBackupService(dataSource, clock = { PlatformTestFixtures.NOW })

        val report = service.deleteAll()

        assertEquals(PlatformTestFixtures.fullSnapshot().counts.total, report.deletedRows)
        assertEquals(PlatformTestFixtures.fullSnapshot().counts, report.deletedCounts)
        assertEquals(1, dataSource.clearCalls)
        assertTrue(dataSource.current.isEmpty())
        assertEquals(listOf("note-1", "note-2"), dataSource.mainAppNotes)
    }

    @Test
    fun `exportTo writes utf8 file and restoreFromFile reads it back`() = runBlocking {
        val dir = newTempDir()
        val file = File(dir, "backup.json")
        val result = service.exportTo(file)

        assertTrue(file.isFile)
        assertTrue(result.bytes > 0)
        assertEquals(file.length(), result.bytes)
        assertEquals(PlatformTestFixtures.fullSnapshot().counts, result.summary.counts)

        val target = InMemoryZhijingBackupDataSource()
        val targetService = ZhijingBackupService(target)
        val report = targetService.restoreFromFile(file)
        assertEquals(PlatformTestFixtures.fullSnapshot(), target.current)
        assertEquals(result.summary.counts, report.counts)
    }

    @Test
    fun `exportTo overwrites an existing file atomically`() = runBlocking {
        val dir = newTempDir()
        val file = File(dir, "backup.json")
        file.writeText("old content", Charsets.UTF_8)

        service.exportTo(file)

        assertFalse(file.readText(Charsets.UTF_8).contains("old content"))
        val decoded = ZhijingBackupJson.decode(file.readText(Charsets.UTF_8))
        assertEquals(PlatformTestFixtures.fullSnapshot(), decoded.snapshot)
    }

    @Test
    fun `corrupted file restore does not write`() = runBlocking {
        val dir = newTempDir()
        val file = File(dir, "broken.json")
        file.writeText("{\"schema\":2,\"format\":\"zhijing-backup\",\"cards\":[", Charsets.UTF_8)

        val target = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val targetService = ZhijingBackupService(target)
        val error = try {
            targetService.restoreFromFile(file)
            fail("应当失败")
            error("unreachable")
        } catch (e: ZhijingBackupException) {
            e
        }
        assertTrue(error is ZhijingBackupException.CorruptedJson)
        assertEquals(0, target.replaceCalls)
        assertEquals(PlatformTestFixtures.fullSnapshot(), target.current)
    }

    @Test
    fun `verifyBackup validates without writing`() = runBlocking {
        val dataSource = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val service = ZhijingBackupService(dataSource)
        val json = service.exportJson()

        val summary = service.verifyBackup(json)

        assertEquals(PlatformTestFixtures.fullSnapshot().counts, summary.counts)
        assertEquals(2, summary.schemaVersion)
        assertEquals(0, dataSource.replaceCalls)
        assertEquals(0, dataSource.clearCalls)
    }

    @Test
    fun `a failed data source replacement leaves previous data intact`() = runBlocking {
        val dataSource = InMemoryZhijingBackupDataSource(PlatformTestFixtures.fullSnapshot())
        val service = ZhijingBackupService(dataSource)
        val json = service.exportJson()
        dataSource.failNextReplace = true

        try {
            service.restore(json)
            fail("应当失败")
        } catch (_: IllegalStateException) {
            // 模拟 SQLite 约束失败：数据源负责回滚，服务不做二次写入。
        }

        assertEquals(PlatformTestFixtures.fullSnapshot(), dataSource.current)
    }

    @Test
    fun `default file name is deterministic for fixed clock and zone`() {
        assertEquals("zhijing-backup-20270115-160000.json", service.defaultFileName())
    }

    private suspend fun assertRestoreFails(
        service: ZhijingBackupService,
        json: String,
    ): ZhijingBackupException {
        return try {
            service.restore(json)
            fail("应当恢复失败")
            error("unreachable")
        } catch (e: ZhijingBackupException) {
            e
        }
    }

    private fun newTempDir(): File {
        val dir = Files.createTempDirectory("zhijing-backup-test").toFile()
        tempDirs += dir
        return dir
    }
}
