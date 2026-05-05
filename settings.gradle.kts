pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "dango"

include("common")
include("manager")
include("velocity-plugin")
include("paper-plugin")
