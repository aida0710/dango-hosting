package com.dango.manager.auth

import kotlin.test.*

class AuthCodeManagerTest {
    private lateinit var authCodeManager: AuthCodeManager

    @BeforeTest
    fun setup() {
        authCodeManager = AuthCodeManager(codeTtlMinutes = 5)
    }

    @Test
    fun `generateCode returns 6 character uppercase alphanumeric code`() {
        val code = authCodeManager.generateCode("uuid-1", "Player1")
        assertEquals(6, code.length)
        assertTrue(code.all { it.isUpperCase() || it.isDigit() })
    }

    @Test
    fun `verifyCode returns player info for valid code`() {
        val code = authCodeManager.generateCode("uuid-1", "Player1")
        val result = authCodeManager.verifyCode(code)
        assertNotNull(result)
        assertEquals("uuid-1", result.playerUuid)
        assertEquals("Player1", result.playerName)
    }

    @Test
    fun `verifyCode returns null for invalid code`() {
        val result = authCodeManager.verifyCode("INVALID")
        assertNull(result)
    }

    @Test
    fun `verifyCode is one-time use - second call returns null`() {
        val code = authCodeManager.generateCode("uuid-1", "Player1")
        assertNotNull(authCodeManager.verifyCode(code))
        assertNull(authCodeManager.verifyCode(code))
    }

    @Test
    fun `generateCode replaces existing code for same player`() {
        val code1 = authCodeManager.generateCode("uuid-1", "Player1")
        val code2 = authCodeManager.generateCode("uuid-1", "Player1")
        assertNotEquals(code1, code2)
        assertNull(authCodeManager.verifyCode(code1))
        assertNotNull(authCodeManager.verifyCode(code2))
    }

    @Test
    fun `expired code returns null`() {
        val manager = AuthCodeManager(codeTtlMinutes = 0)
        val code = manager.generateCode("uuid-1", "Player1")
        // TTL=0なので即期限切れ
        Thread.sleep(50)
        assertNull(manager.verifyCode(code))
    }
}
