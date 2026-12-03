pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "Gridlock"
// :domain = pure Kotlin rules engine (no Android imports), :sim = headless balance simulator.
// The Android :app module (Compose UI) will be added here later.
include(":domain", ":sim")
