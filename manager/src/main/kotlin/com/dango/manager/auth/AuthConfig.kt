package com.dango.manager.auth

@Suppress("MayBeConstant")
object AuthConfig {
    val jwtSecret: String = requireEnv("JWT_SECRET")
    val jwtIssuer: String = "dango"
    val jwtAudience: String = "dango-web"
    val jwtExpireHours: Long = 24
    val internalApiKey: String = requireEnv("INTERNAL_API_KEY")

    private fun requireEnv(name: String): String {
        val value = System.getenv(name)
        if (value.isNullOrBlank()) {
            if (System.getProperty("TESTING") != null) {
                return "test-$name-value"
            }
            error("$name environment variable is required")
        }
        return value
    }
}
