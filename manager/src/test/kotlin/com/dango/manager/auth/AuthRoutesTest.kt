package com.dango.manager.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.dango.common.api.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthRoutesTest {
    private lateinit var authCodeManager: AuthCodeManager

    @BeforeTest
    fun setup() {
        authCodeManager = AuthCodeManager(codeTtlMinutes = 5)
    }

    private fun ApplicationTestBuilder.setupApp() {
        application {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            install(Authentication) {
                bearer("internal") {
                    authenticate { credential ->
                        if (credential.token == AuthConfig.internalApiKey) {
                            UserIdPrincipal("internal-service")
                        } else {
                            null
                        }
                    }
                }
                jwt("web") {
                    realm = "dango"
                    verifier(
                        JWT
                            .require(Algorithm.HMAC256(AuthConfig.jwtSecret))
                            .withIssuer(AuthConfig.jwtIssuer)
                            .withAudience(AuthConfig.jwtAudience)
                            .build(),
                    )
                    validate { credential ->
                        val uuid = credential.payload.getClaim("uuid")?.asString()
                        if (uuid != null) JWTPrincipal(credential.payload) else null
                    }
                }
            }
            routing {
                route("/api") {
                    authenticate("internal") {
                        route("/internal") {
                            internalAuthRoutes(authCodeManager)
                        }
                    }
                    route("/auth") {
                        publicAuthRoutes(authCodeManager)
                    }
                }
            }
        }
    }

    @Test
    fun `generate-code requires internal auth`() =
        testApplication {
            setupApp()
            val response =
                client.post("/api/internal/auth/generate-code") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"playerUuid":"uuid-1","playerName":"Player1"}""")
                }
            assertEquals(HttpStatusCode.Unauthorized, response.status)
        }

    @Test
    fun `generate-code returns code with valid api key`() =
        testApplication {
            setupApp()
            val client =
                createClient {
                    install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }
            val response =
                client.post("/api/internal/auth/generate-code") {
                    contentType(ContentType.Application.Json)
                    header("Authorization", "Bearer ${AuthConfig.internalApiKey}")
                    setBody(GenerateCodeRequest("uuid-1", "Player1"))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.body<GenerateCodeResponse>()
            assertEquals(6, body.code.length)
        }

    @Test
    fun `verify-code returns JWT for valid code`() =
        testApplication {
            setupApp()
            val code = authCodeManager.generateCode("uuid-1", "Player1")
            val client =
                createClient {
                    install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }
            val response =
                client.post("/api/auth/verify-code") {
                    contentType(ContentType.Application.Json)
                    setBody(VerifyCodeRequest(code))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.body<VerifyCodeResponse>()
            assertEquals("uuid-1", body.playerUuid)
            assertEquals("Player1", body.playerName)
            assertTrue(body.token.isNotEmpty())
        }

    @Test
    fun `verify-code returns 401 for invalid code`() =
        testApplication {
            setupApp()
            val client =
                createClient {
                    install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }
            val response =
                client.post("/api/auth/verify-code") {
                    contentType(ContentType.Application.Json)
                    setBody(VerifyCodeRequest("BADCODE"))
                }
            assertEquals(HttpStatusCode.Unauthorized, response.status)
        }

    @Test
    fun `me returns player info for valid JWT`() =
        testApplication {
            setupApp()
            // まずverify-codeでJWTを取得
            val code = authCodeManager.generateCode("uuid-1", "Player1")
            val client =
                createClient {
                    install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }
            val verifyResponse =
                client.post("/api/auth/verify-code") {
                    contentType(ContentType.Application.Json)
                    setBody(VerifyCodeRequest(code))
                }
            val jwt = verifyResponse.body<VerifyCodeResponse>().token

            val meResponse =
                client.get("/api/auth/me") {
                    header("Authorization", "Bearer $jwt")
                }
            assertEquals(HttpStatusCode.OK, meResponse.status)
            val me = meResponse.body<MeResponse>()
            assertEquals("uuid-1", me.playerUuid)
            assertEquals("Player1", me.playerName)
        }

    @Test
    fun `me returns 401 without auth header`() =
        testApplication {
            setupApp()
            val response = client.get("/api/auth/me")
            assertEquals(HttpStatusCode.Unauthorized, response.status)
        }

    @Test
    fun `me returns 401 for invalid token`() =
        testApplication {
            setupApp()
            val response =
                client.get("/api/auth/me") {
                    header("Authorization", "Bearer invalid-token-here")
                }
            assertEquals(HttpStatusCode.Unauthorized, response.status)
        }
}
