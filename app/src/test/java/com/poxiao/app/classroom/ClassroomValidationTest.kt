package com.poxiao.app.classroom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ClassroomValidationTest {

    @Test
    fun `normalizes base urls and rejects unsupported schemes`() {
        assertEquals(
            ClassroomValidation.DEFAULT_BASE_URL,
            ClassroomValidation.normalizeBaseUrl("  http://10.0.2.2:8000/  "),
        )
        assertEquals(
            "http://10.0.2.2:8000",
            ClassroomValidation.normalizeBaseUrl("http://10.0.2.2:8000/api/"),
        )
        assertEquals(
            "https://example.com/prefix",
            ClassroomValidation.normalizeBaseUrl("https://example.com/prefix/api"),
        )
        assertNull(ClassroomValidation.baseUrlError("http://192.168.1.8:8000"))
        assertNotNull(ClassroomValidation.baseUrlError(""))
        assertNotNull(ClassroomValidation.baseUrlError("ftp://example.com"))
        assertNotNull(ClassroomValidation.baseUrlError("http://example.com/a b"))
        assertNotNull(ClassroomValidation.baseUrlError("http://"))
    }

    @Test
    fun `validates email and password`() {
        assertEquals("name@example.com", ClassroomValidation.normalizeEmail(" Name@Example.COM "))
        assertNull(ClassroomValidation.emailError("name@example.com"))
        assertNull(ClassroomValidation.emailError("a.b+c@sub.example.edu"))
        assertNotNull(ClassroomValidation.emailError(""))
        assertNotNull(ClassroomValidation.emailError("not-an-email"))
        assertNotNull(ClassroomValidation.emailError("a@b"))
        assertNotNull(ClassroomValidation.emailError("a@b.c d"))

        assertNull(ClassroomValidation.passwordError("12345678"))
        assertNotNull(ClassroomValidation.passwordError(""))
        assertNotNull(ClassroomValidation.passwordError("1234567"))
        assertNotNull(ClassroomValidation.passwordError("x".repeat(129)))
    }

    @Test
    fun `normalizes six character join codes`() {
        assertEquals("PX2026", ClassroomValidation.normalizeJoinCode(" px2026 "))
        assertNull(ClassroomValidation.joinCodeError("px2026"))
        assertNull(ClassroomValidation.joinCodeError("AB12CD"))
        assertNotNull(ClassroomValidation.joinCodeError(""))
        assertNotNull(ClassroomValidation.joinCodeError("PX202"))
        assertNotNull(ClassroomValidation.joinCodeError("PX20266"))
        assertNotNull(ClassroomValidation.joinCodeError("PX-202"))
    }

    @Test
    fun `validates display name question answer and goal inputs`() {
        assertNull(ClassroomValidation.displayNameError("陈一诺"))
        assertNotNull(ClassroomValidation.displayNameError("   "))
        assertNotNull(ClassroomValidation.displayNameError("x".repeat(41)))

        assertNull(ClassroomValidation.questionBodyError("这道题怎么理解？"))
        assertNotNull(ClassroomValidation.questionBodyError("   "))
        assertNotNull(ClassroomValidation.questionBodyError("x".repeat(501)))

        assertNull(ClassroomValidation.answerBodyError("先画图"))
        assertNotNull(ClassroomValidation.answerBodyError(""))
        assertNotNull(ClassroomValidation.answerBodyError("x".repeat(501)))

        assertNull(ClassroomValidation.goalTitleError("本周共学"))
        assertNotNull(ClassroomValidation.goalTitleError("   "))
        assertNotNull(ClassroomValidation.goalTitleError("x".repeat(61)))

        assertNull(ClassroomValidation.goalTargetError("1"))
        assertNull(ClassroomValidation.goalTargetError("1000000"))
        assertNotNull(ClassroomValidation.goalTargetError(""))
        assertNotNull(ClassroomValidation.goalTargetError("abc"))
        assertNotNull(ClassroomValidation.goalTargetError("0"))
        assertNotNull(ClassroomValidation.goalTargetError("1000001"))
    }

    @Test
    fun `validates report reasons and maps labels`() {
        listOf("spam", "abuse", "privacy", "other").forEach { reason ->
            assertNull(ClassroomValidation.reportReasonError(reason))
        }
        assertNotNull(ClassroomValidation.reportReasonError("unknown"))
        assertEquals("刷屏或广告", ClassroomValidation.reportReasonLabel("spam"))
        assertEquals("攻击性内容", ClassroomValidation.reportReasonLabel("abuse"))
        assertEquals("泄露隐私", ClassroomValidation.reportReasonLabel("privacy"))
        assertEquals("其他", ClassroomValidation.reportReasonLabel("other"))
        assertEquals("其他", ClassroomValidation.reportReasonLabel("unknown"))
    }
}
