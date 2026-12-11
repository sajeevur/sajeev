plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.sajeev.leorides"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.sajeev.leorides"
        minSdk = 26
        targetSdk = 35
        versionCode = 1 + (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()
        versionName = "1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }
    // Same fixed key as the Firewall app (GitHub secrets), so every CI build installs over the previous one.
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
    lint { checkReleaseBuilds = false }
}
dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
}
