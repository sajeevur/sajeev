plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.sajeev.mail"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.sajeev.mail"
        minSdk = 26
        targetSdk = 35
        versionCode = 100 + (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()
        versionName = "1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }
    // Its own fixed key (from GitHub secrets MAIL_SIGNING_KEYSTORE / MAIL_SIGNING_PASSWORD),
    // so every CI build updates the previous install in place.
    val ks = file("release.keystore")
    val ksPass = System.getenv("MAIL_SIGNING_PASSWORD")
    signingConfigs {
        create("fixed") {
            storeFile = ks
            storePassword = ksPass
            keyAlias = "mail"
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
    packaging { resources { excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.md") } }
}
dependencies {
    // JavaMail for Android: IMAP (read / move / delete) and SMTP (mailto unsubscribe).
    implementation("com.sun.mail:android-mail:1.6.7")
    implementation("com.sun.mail:android-activation:1.6.7")
    // Google sign-in (account picker + "Allow" screen) for Gmail access without a password.
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    // Pull down to refresh.
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    // Share downloaded attachments with other apps (FileProvider).
    implementation("androidx.core:core:1.13.1")
}
