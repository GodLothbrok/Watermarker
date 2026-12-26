import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

fun resolveAppVersion(): Pair<Int, String> {
    val envVersionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull()
    val envVersionName = System.getenv("APP_VERSION_NAME")
    if (envVersionCode != null && !envVersionName.isNullOrBlank()) {
        return Pair(envVersionCode, envVersionName)
    }

    val versionPropsFile = rootProject.file("version.properties")
    val versionProps = Properties()
    if (versionPropsFile.exists()) {
        versionPropsFile.inputStream().use { versionProps.load(it) }
    }

    val major = versionProps.getProperty("VERSION_MAJOR", "1").toInt()
    val minor = versionProps.getProperty("VERSION_MINOR", "0").toInt()
    var patch = versionProps.getProperty("VERSION_PATCH", "0").toInt()
    var code = versionProps.getProperty("VERSION_CODE", "1").toInt()

    val isCi = System.getenv("CI") == "true"
    val skipBump = project.hasProperty("skipVersionBump") && project.property("skipVersionBump") == "true"
    val requestedTasks = gradle.startParameter.taskNames.joinToString(" ").lowercase()
    val isBuildTask = listOf("assemble", "bundle", "install").any { requestedTasks.contains(it) }

    if (isBuildTask && !isCi && !skipBump) {
        patch += 1
        code += 1
        versionProps.setProperty("VERSION_MAJOR", major.toString())
        versionProps.setProperty("VERSION_MINOR", minor.toString())
        versionProps.setProperty("VERSION_PATCH", patch.toString())
        versionProps.setProperty("VERSION_CODE", code.toString())
        versionPropsFile.outputStream().use { versionProps.store(it, "Auto-incremented on every build") }
        println("Cebong Watermark version bumped -> $major.$minor.$patch (code $code)")
    }

    return Pair(code, "$major.$minor.$patch")
}

val appVersion = resolveAppVersion()

android {
    namespace = "com.ciater.cebongwatermark"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ciater.cebongwatermark"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersion.first
        versionName = appVersion.second
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity-ktx:1.9.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
}
