plugins {
    kotlin("plugin.serialization")
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")

    // Ktor Client (shared by velocity-plugin and paper-plugin)
    api("io.ktor:ktor-client-core:3.4.0")
    api("io.ktor:ktor-client-cio:3.4.0")
    api("io.ktor:ktor-client-content-negotiation:3.4.0")
    api("io.ktor:ktor-serialization-kotlinx-json:3.4.0")
}
