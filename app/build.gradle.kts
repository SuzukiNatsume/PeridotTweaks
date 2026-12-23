plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.suzukinatsume.stackedsignal"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "io.github.suzukinatsume.stackedsignal"
        minSdk = 33
        targetSdk = 36
        versionCode = 6
        versionName = "3.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.4")
    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")
}

tasks.register<Zip>("bundlePeridotTweaks") {
    dependsOn("assembleDebug")
    from(rootProject.file("visual"))
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk")) { rename { "PeridotTweaks.apk" } }
    archiveFileName.set("Peridot-Tweaks-3.0.zip")
    destinationDirectory.set(rootProject.layout.buildDirectory.dir("outputs"))
}
