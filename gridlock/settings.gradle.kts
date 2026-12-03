pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "Gridlock"
// :domain = pure Kotlin rules engine (no Android imports), :sim = headless balance simulator,
// :app = the Android game (Jetpack Compose).
include(":domain", ":sim", ":app")
