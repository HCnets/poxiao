package com.poxiao.app.zhijing.platform

import com.poxiao.app.zhijing.platform.backup.PlanOverrideBackup
import com.poxiao.app.zhijing.platform.backup.ZhijingBackupException
import com.poxiao.app.zhijing.platform.backup.ZhijingBackupJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ZhijingBackupCodecTest {

    private val snapshot = PlatformTestFixtures.fullSnapshot()

    @Test
    fun `v2 full snapshot round trips every table`() {
        val json = ZhijingBackupJson.encode(snapshot, PlatformTestFixtures.NOW, "test")

        assertTrue(json.contains("\"format\": \"zhijing-backup\""))
        assertTrue(json.contains("\"schema\": 2"))
        assertTrue(json.contains("\"exportedAt\": ${PlatformTestFixtures.NOW}"))
        assertTrue(json.contains("\"counts\""))
        assertFalse("rowId 属于数据库自增实现，不应进入备份", json.contains("rowId"))

        val decoded = ZhijingBackupJson.decode(json)
        assertEquals(2, decoded.schemaVersion)
        assertEquals(PlatformTestFixtures.NOW, decoded.exportedAt)
        assertEquals(snapshot, decoded.snapshot)
        assertEquals(snapshot.counts, decoded.snapshot.counts)
        assertEquals(2, decoded.snapshot.planOverrides.size)
        assertEquals(
            PlanOverrideBackup(
                targetId = "target-1",
                sourceId = "card-1",
                fromDateEpochDay = PlatformTestFixtures.TODAY.toEpochDay(),
                toDateEpochDay = PlatformTestFixtures.TODAY.plusDays(1).toEpochDay(),
                fromStartMinute = 480,
                toStartMinute = 600,
                sequence = 1,
                undoneAt = null,
            ),
            decoded.snapshot.planOverrides.first(),
        )
    }

    @Test
    fun `compact encoding is still valid JSON and decodes identically`() {
        val json = ZhijingBackupJson.encode(snapshot, PlatformTestFixtures.NOW, "test", pretty = false)
        assertFalse(json.contains("\n"))
        assertEquals(snapshot, ZhijingBackupJson.decode(json).snapshot)
    }

    @Test
    fun `v1 legacy backup decodes into v2 snapshot with empty v2 tables`() {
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

        val decoded = ZhijingBackupJson.decode(v1)
        assertEquals(1, decoded.schemaVersion)
        assertEquals(1, decoded.snapshot.cards.size)
        assertEquals("legacy-card", decoded.snapshot.cards.first().id)
        assertEquals("矩阵", decoded.snapshot.cards.first().chapter)
        assertEquals(1, decoded.snapshot.targets.size)
        assertTrue(decoded.snapshot.reviewLogs.isEmpty())
        assertTrue(decoded.snapshot.planV2.isEmpty())
        assertTrue(decoded.snapshot.papers.isEmpty())
        assertEquals(2, decoded.snapshot.counts.total)
    }

    @Test
    fun `future schema is rejected before any structure access`() {
        val error = assertDecodeFails("""{"format":"zhijing-backup","schema":99,"cards":[]}""")
        assertTrue(error is ZhijingBackupException.FutureSchema)
        assertEquals(99, (error as ZhijingBackupException.FutureSchema).found)
        assertEquals(2, error.current)
    }

    @Test
    fun `schema zero and missing schema are corrupted`() {
        assertTrue(assertDecodeFails("""{"schema":0}""") is ZhijingBackupException.CorruptedJson)
        assertTrue(assertDecodeFails("""{"cards":[]}""") is ZhijingBackupException.CorruptedJson)
        assertTrue(assertDecodeFails("""{"schema":"1"}""") is ZhijingBackupException.CorruptedJson)
    }

    @Test
    fun `v2 requires the zhijing format marker`() {
        assertTrue(
            assertDecodeFails("""{"schema":2,"format":"other","cards":[]}""")
                is ZhijingBackupException.CorruptedJson,
        )
        assertTrue(
            assertDecodeFails("""{"schema":2,"cards":[]}""")
                is ZhijingBackupException.CorruptedJson,
        )
    }

    @Test
    fun `invalid json and wrong node types are corrupted`() {
        assertTrue(assertDecodeFails("") is ZhijingBackupException.CorruptedJson)
        assertTrue(assertDecodeFails("{\"schema\":") is ZhijingBackupException.CorruptedJson)
        assertTrue(assertDecodeFails("[]") is ZhijingBackupException.CorruptedJson)
        assertTrue(
            assertDecodeFails("""{"schema":1,"cards":5}""")
                is ZhijingBackupException.CorruptedJson,
        )
        assertTrue(
            assertDecodeFails("""{"schema":1,"cards":[1]}""")
                is ZhijingBackupException.CorruptedJson,
        )
    }

    @Test
    fun `duplicate primary ids are rejected`() {
        val duplicated = snapshot.copy(cards = snapshot.cards + snapshot.cards.first())
        val json = ZhijingBackupJson.encode(duplicated, PlatformTestFixtures.NOW, "test")
        val error = assertDecodeFails(json)
        assertTrue(error is ZhijingBackupException.InvalidPayload)
        assertTrue(error.message!!.contains("知识卡 id 重复"))
    }

    @Test
    fun `duplicate composite keys are rejected`() {
        val duplicated = snapshot.copy(
            paperTagCards = snapshot.paperTagCards + snapshot.paperTagCards.first(),
        )
        val json = ZhijingBackupJson.encode(duplicated, PlatformTestFixtures.NOW, "test")
        val error = assertDecodeFails(json)
        assertTrue(error is ZhijingBackupException.InvalidPayload)
        assertTrue(error.message!!.contains("标签-卡片关联"))
    }

    @Test
    fun `duplicate paper question number is rejected`() {
        val original = snapshot.paperQuestions.first()
        val duplicated = original.copy(id = "paper-question-clone")
        val broken = snapshot.copy(paperQuestions = snapshot.paperQuestions + duplicated)
        val json = ZhijingBackupJson.encode(broken, PlatformTestFixtures.NOW, "test")
        val error = assertDecodeFails(json)
        assertTrue(error is ZhijingBackupException.InvalidPayload)
        assertTrue(error.message!!.contains("真题题目 (paperId, number)"))
    }

    @Test
    fun `dangling paper foreign keys are rejected`() {
        val broken = snapshot.copy(
            paperQuestions = snapshot.paperQuestions.mapIndexed { index, question ->
                if (index == 0) question.copy(paperId = "missing-paper") else question
            },
        )
        val json = ZhijingBackupJson.encode(broken, PlatformTestFixtures.NOW, "test")
        val error = assertDecodeFails(json)
        assertTrue(error is ZhijingBackupException.InvalidPayload)
        assertTrue(error.message!!.contains("不存在的试卷 missing-paper"))
    }

    @Test
    fun `unknown fields are ignored for forward compatibility`() {
        val json = ZhijingBackupJson.encode(snapshot, PlatformTestFixtures.NOW, "test")
        val withUnknown = json.replaceFirst("{", "{\n  \"futureField\": {\"nested\": [1,2,3]},")
        val decoded = ZhijingBackupJson.decode(withUnknown)
        assertEquals(snapshot, decoded.snapshot)
    }

    @Test
    fun `counts are informational and do not drive restore`() {
        val json = ZhijingBackupJson.encode(snapshot, PlatformTestFixtures.NOW, "test")
        val tampered = json.replaceFirst(
            "\"cards\": ${snapshot.cards.size}",
            "\"cards\": 999999",
        )
        // 若替换没有命中，也要保证原 JSON 可解码；命中时计数被忽略。
        val decoded = ZhijingBackupJson.decode(tampered)
        assertEquals(snapshot.cards.size, decoded.snapshot.cards.size)
        assertEquals(snapshot, decoded.snapshot)
    }

    @Test
    fun `every entity field is present in backup json`() {
        val json = ZhijingBackupJson.encode(snapshot, PlatformTestFixtures.NOW, "test")
        val root = com.poxiao.app.zhijing.platform.json.MiniJson.parse(json)
            as com.poxiao.app.zhijing.platform.json.JsonValue.Obj

        val samples: List<Pair<String, Any>> = listOf(
            "targets" to snapshot.targets.first(),
            "points" to snapshot.examPoints.first(),
            "cards" to snapshot.cards.first(),
            "questions" to snapshot.questions.first(),
            "memory" to snapshot.memoryStates.first(),
            "answers" to snapshot.answers.first(),
            "plan" to snapshot.planItems.first(),
            "reviewLogs" to snapshot.reviewLogs.first(),
            "planV2" to snapshot.planV2.first(),
            "planOverrides" to snapshot.planOverrides.first(),
            "papers" to snapshot.papers.first(),
            "paperQuestions" to snapshot.paperQuestions.first(),
            "paperTags" to snapshot.paperTags.first(),
            "paperTagCards" to snapshot.paperTagCards.first(),
            "paperQuestionTags" to snapshot.paperQuestionTags.first(),
            "mockPapers" to snapshot.mockPapers.first(),
            "mockAttempts" to snapshot.mockAttempts.first(),
            "mockAnswers" to snapshot.mockAnswers.first(),
            "importJobs" to snapshot.importJobs.first(),
        )

        for ((arrayKey, sample) in samples) {
            val array = root[arrayKey] as com.poxiao.app.zhijing.platform.json.JsonValue.Arr
            val objectNode = array.items.first() as com.poxiao.app.zhijing.platform.json.JsonValue.Obj
            val expected = sample.javaClass.declaredFields
                .filterNot { field ->
                    field.isSynthetic || java.lang.reflect.Modifier.isStatic(field.modifiers)
                }
                .map { it.name }
                .toSet()
            assertEquals(
                "$arrayKey 的 JSON 字段与实体字段不一致",
                expected,
                objectNode.fields.keys,
            )
        }
    }

    private fun assertDecodeFails(json: String): ZhijingBackupException {
        try {
            ZhijingBackupJson.decode(json)
            fail("应当解码失败")
            error("unreachable")
        } catch (e: ZhijingBackupException) {
            return e
        }
    }
}
