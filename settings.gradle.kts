pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "tearoom-android-kit"
include(":unlock", ":unlock-ui", ":permissions", ":permissions-ui", ":review", ":looks", ":widgets", ":testing")
