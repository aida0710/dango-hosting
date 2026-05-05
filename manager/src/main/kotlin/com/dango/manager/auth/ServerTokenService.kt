package com.dango.manager.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import java.util.*
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class ServerTokenService(
    internalApiKey: String = AuthConfig.internalApiKey,
) {
    private val algorithm: Algorithm

    init {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(internalApiKey.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val derivedKey = mac.doFinal("server-token-signing-key".toByteArray(Charsets.UTF_8))
        algorithm = Algorithm.HMAC256(derivedKey)
    }

    fun generateServerToken(serverName: String): String =
        JWT
            .create()
            .withSubject(serverName)
            .withClaim("scope", "dynamic-server")
            .withIssuedAt(Date())
            .sign(algorithm)

    fun verifyServerToken(token: String): String? =
        try {
            val verifier =
                JWT
                    .require(algorithm)
                    .withClaim("scope", "dynamic-server")
                    .build()
            val decoded = verifier.verify(token)
            decoded.subject
        } catch (_: JWTVerificationException) {
            null
        }
}
