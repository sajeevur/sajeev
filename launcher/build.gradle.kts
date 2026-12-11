plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.sajeev.launcher"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.sajeev.launcher"
        minSdk = 31
        targetSdk = 35
        versionCode = 100 + (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()
        versionName = "1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }
    // Same fixed key as Firewall (from GitHub secrets) so each CI build updates the previous install.
    val ks = rootProject.file("app/release.keystore")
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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName(if (ks.exists() && ksPass != null) "fixed" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
            it.systemProperty("iconsOut", rootProject.file("launcher/build/icon-test").absolutePath)
        }
    }
}
dependencies {
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
