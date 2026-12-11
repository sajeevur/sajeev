plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.sajeev.firewall"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.sajeev.firewall"
        minSdk = 26
        targetSdk = 35
        versionCode = 100 + (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()
        versionName = "3." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }
    // Fixed key (from GitHub secrets) so every CI build updates the previous install in place.
    val ks = file("release.keystore")
    val ksPass = System.getenv("SIGNING_PASSWORD")
    signingConfigs {
        create("fixed") {
            storeFile = ks
            storePassword = ksPass
            keyAlias = "firewall"
            keyPassword = ksPass
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (ks.exists() && ksPass != null) "fixed" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
