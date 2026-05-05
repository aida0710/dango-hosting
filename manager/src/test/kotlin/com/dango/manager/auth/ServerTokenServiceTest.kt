package com.dango.manager.auth

import kotlin.test.*

class ServerTokenServiceTest {
    private val apiKey = "test-api-key-12345"
    private val service = ServerTokenService(apiKey)

    @Test
    fun `generateServerToken returns non-empty token`() {
        val token = service.generateServerToken("mc-test")
        assertTrue(token.isNotEmpty())
    }

    @Test
    fun `verifyServerToken returns server name for valid token`() {
        val token = service.generateServerToken("mc-test")
        val result = service.verifyServerToken(token)
        assertEquals("mc-test", result)
    }

    @Test
    fun `verifyServerToken returns null for invalid token`() {
        assertNull(service.verifyServerToken("invalid-token"))
    }

    @Test
    fun `verifyServerToken returns null for token from different key`() {
        val otherService = ServerTokenService("different-key")
        val token = otherService.generateServerToken("mc-test")
        assertNull(service.verifyServerToken(token))
    }

    @Test
    fun `different servers get different tokens`() {
        val token1 = service.generateServerToken("mc-server1")
        val token2 = service.generateServerToken("mc-server2")
        assertNotEquals(token1, token2)
    }

    @Test
    fun `token contains correct server name`() {
        val serverName = "mc-my-server"
        val token = service.generateServerToken(serverName)
        val verified = service.verifyServerToken(token)
        assertEquals(serverName, verified)
    }
}
