package com.poxiao.app.classroom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class ClassroomJsonAndMappingTest {

    @Test
    fun `parses nested json values and unicode escapes`() {
        val value = ClassroomJson.parse(
            """
            {
              "name": "\u5357\u5de5\u7834\u6653",
              "count": 12,
              "ratio": -3.5e2,
              "enabled": true,
              "missing": null,
              "items": [1, "two", false, {"nested": "值"}]
            }
            """.trimIndent()
        )
        val root = value as ClassroomJsonObject
        assertEquals("南工破晓", root.string("name"))
        assertEquals(12, root.int("count"))
        assertEquals(-350.0, root.double("ratio") ?: 0.0, 0.0001)
        assertEquals(true, root.boolean("enabled"))
        assertTrue(root["missing"] is ClassroomJsonNull)
        val items = root.array("items")
        assertNotNull(items)
        assertEquals(4, items!!.items.size)
        assertEquals("two", (items.items[1] as ClassroomJsonString).value)
        assertEquals("值", ((items.items[3] as ClassroomJsonObject)).string("nested"))
    }

    @Test
    fun `stringifies and round trips objects arrays and escaping`() {
        val source = ClassroomJson.obj(
            "text" to ClassroomJson.string("南工\"破晓\n第二行\t制表"),
            "number" to ClassroomJson.number(42.5),
            "flag" to ClassroomJson.bool(false),
            "nothing" to ClassroomJsonNull,
            "list" to ClassroomJson.array(
                listOf(
                    ClassroomJson.string("a"),
                    ClassroomJson.number(1),
                )
            ),
        )
        val encoded = ClassroomJson.stringify(source)
        assertTrue(encoded.contains("\\\""))
        assertTrue(encoded.contains("\\n"))
        val reparsed = ClassroomJson.parse(encoded) as ClassroomJsonObject
        assertEquals("南工\"破晓\n第二行\t制表", reparsed.string("text"))
        assertEquals(42.5, reparsed.double("number") ?: 0.0, 0.0001)
        assertEquals(false, reparsed.boolean("flag"))
        assertTrue(reparsed["nothing"] is ClassroomJsonNull)
        assertEquals(2, reparsed.array("list")?.items?.size)
    }

    @Test
    fun `rejects malformed json`() {
        listOf(
            "",
            "{",
            "{\"a\":1",
            "{\"a\":1,}",
            "[1,2,]",
            "\"unterminated",
            "{\"a\" 1}",
            "true false",
            "{\"a\":\"\\q\"}",
        ).forEach { bad ->
            assertThrows("should reject: $bad", ClassroomJsonException::class.java) {
                ClassroomJson.parse(bad)
            }
        }
    }

    @Test
    fun `maps login session without exposing email`() {
        val session = ClassroomMappings.parseSession(
            """
            {
              "token": "px_token",
              "token_type": "bearer",
              "expires_at": "2026-11-25T00:00:00Z",
              "user": {
                "id": 7,
                "email": "private@example.com",
                "role": "student",
                "display_name": "陈一诺",
                "tenant_id": 2,
                "tenant_name": "演示学校",
                "created_at": "2026-11-22T00:00:00Z"
              }
            }
            """.trimIndent()
        )
        assertEquals("px_token", session.token)
        assertEquals(7L, session.user.id)
        assertEquals("student", session.user.role)
        assertTrue(session.user.isStudent)
        assertFalse(session.user.isTeacher)
        assertEquals("陈一诺", session.user.displayName)
        assertEquals("演示学校", session.user.tenantName)
    }

    @Test
    fun `maps class list and join result`() {
        val classes = ClassroomMappings.parseClassList(
            """
            [
              {"id":1,"name":"算法班","join_code":"PX2026","member_count":12,
               "teacher_name":"王老师","created_at":"2026-11-22T00:00:00Z"},
              {"id":2,"name":"二班","join_code":null,"member_count":0,
               "teacher_name":null,"created_at":"2026-11-22T00:00:00Z"}
            ]
            """.trimIndent()
        )
        assertEquals(2, classes.size)
        assertEquals("PX2026", classes[0].joinCode)
        assertEquals(12, classes[0].memberCount)
        assertNull(classes[1].joinCode)
        assertEquals(0, classes[1].memberCount)

        val joined = ClassroomMappings.parseClassSummary(
            """
            {"id":3,"name":"加入班","join_code":null,"member_count":6,
             "teacher_name":"李老师","created_at":"2026-11-22T00:00:00Z",
             "already_member":false,"tenant_bound":true}
            """.trimIndent()
        )
        assertEquals(3L, joined.id)
        assertEquals(6, joined.memberCount)
    }

    @Test
    fun `maps costudy goals and computes units`() {
        val overview = ClassroomMappings.parseCoStudy(
            """
            {
              "class_id": 1,
              "goals": [
                {"id":9,"title":"本周共学","goal_type":"minutes","target_value":100,
                 "period_start":"2026-11-16","period_end":"2026-11-22",
                 "total_progress":42,"participants":8,"opted_out_count":1,
                 "percent":42.0,"remaining":58,"days_left":1,"state":"active",
                 "opted_out_by_me":true,"privacy_note":"仅聚合"}
              ],
              "privacy_note": "仅聚合"
            }
            """.trimIndent()
        )
        assertEquals(1L, overview.classId)
        val goal = overview.currentGoal
        assertNotNull(goal)
        assertEquals(42, goal!!.totalProgress)
        assertEquals("分钟", goal.unitLabel)
        assertEquals(0.42f, goal.progressFraction, 0.0001f)
        assertTrue(goal.optedOutByMe)
        assertEquals("仅聚合", overview.privacyNote)
    }

    @Test
    fun `maps anonymous qa nested answers`() {
        val feed = ClassroomMappings.parseQaFeed(
            """
            {
              "class_id": 2,
              "questions": [
                {"id":11,"alias":"同学#A1B2","body":"怎么理解边界？",
                 "created_at":"2026-11-22T00:00:00Z",
                 "answers":[
                   {"id":12,"alias":"同学#C3D4","body":"先画图。",
                    "created_at":"2026-11-22T00:01:00Z"}
                 ]}
              ],
              "privacy_note":"匿名"
            }
            """.trimIndent()
        )
        assertEquals(1, feed.questions.size)
        val question = feed.questions.first()
        assertEquals("同学#A1B2", question.alias)
        assertEquals(1, question.answers.size)
        assertEquals("同学#C3D4", question.answers.first().alias)
        assertEquals("先画图。", question.answers.first().body)

        val answer = ClassroomMappings.parseAnswer(
            """{"id":13,"alias":"同学#E5F6","body":"回答","created_at":"x"}"""
        )
        assertEquals(13L, answer.id)
    }

    @Test
    fun `maps weekly report aggregate and suppressed variants`() {
        val report = ClassroomMappings.parseWeeklyReport(
            """
            {
              "class_id": 1,
              "class_name": "算法班",
              "week_start": "2026-11-16",
              "week_end": "2026-11-22",
              "total_students": 6,
              "active_students": 5,
              "total_minutes": 300,
              "avg_minutes_per_active_student": 60.0,
              "cards_reviewed": 200,
              "correct_count": 150,
              "review_accuracy": 0.75,
              "daily": [{"date":"2026-11-16","minutes":40,"active_students":4}],
              "students": [{"student_id":3,"display_name":"学生甲","minutes":80,
                            "cards_reviewed":50,"correct_count":40,
                            "accuracy":0.8,"active_days":3}],
              "suppressed": false,
              "reason": null
            }
            """.trimIndent()
        )
        assertEquals("算法班", report.className)
        assertEquals(6, report.totalStudents)
        assertEquals(5, report.activeStudents)
        assertEquals(0.8333f, report.activeRate, 0.001f)
        assertEquals(1, report.daily.size)
        assertEquals(1, report.students.size)
        assertEquals("学生甲", report.students.first().displayName)

        val suppressed = ClassroomMappings.parseWeeklyReport(
            """
            {"class_id":1,"class_name":"小班","week_start":"2026-11-16",
             "week_end":"2026-11-22","total_students":2,"active_students":2,
             "total_minutes":30,"avg_minutes_per_active_student":15.0,
             "cards_reviewed":10,"correct_count":8,"review_accuracy":0.8,
             "daily":[],"students":[],"suppressed":true,
             "reason":"少于 5 人，按隐私规则不展示个人明细"}
            """.trimIndent()
        )
        assertTrue(suppressed.suppressed)
        assertTrue(suppressed.students.isEmpty())
        assertNotNull(suppressed.reason)
    }

    @Test
    fun `rejects missing required fields`() {
        assertThrows(ClassroomDataException::class.java) {
            ClassroomMappings.parseSession("""{"user":{"id":1,"role":"student","display_name":"x"}}""")
        }
        assertThrows(ClassroomDataException::class.java) {
            ClassroomMappings.parseClassList("""{"not":"an array"}""")
        }
        assertThrows(ClassroomDataException::class.java) {
            ClassroomMappings.parseWeeklyReport("""{"class_id":1}""")
        }
    }

    @Test
    fun `api client normalizes configurable base url without secrets`() {
        val client = ClassroomApiClient()
        assertEquals(ClassroomValidation.DEFAULT_BASE_URL, client.baseUrl)
        assertFalse(client.isSignedIn)
        client.updateBaseUrl("http://127.0.0.1:9000/api/")
        assertEquals("http://127.0.0.1:9000", client.baseUrl)
        client.updateBaseUrl("https://school.example/classroom/")
        assertEquals("https://school.example/classroom", client.baseUrl)
        client.signOut()
        assertFalse(client.isSignedIn)
        assertThrows(IllegalArgumentException::class.java) {
            client.updateBaseUrl("ftp://school.example")
        }
    }
}
