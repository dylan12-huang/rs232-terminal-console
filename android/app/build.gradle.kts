plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val webRootDir = rootProject.projectDir.parentFile
val generatedWebAssetsDir = layout.buildDirectory.dir("generated/webAssets")
val generatedWebResDir = layout.buildDirectory.dir("generated/webRes")

val syncWebAssets by tasks.registering {
    inputs.files(
        File(webRootDir, "index.html"),
        File(webRootDir, "RS232Terminal.html"),
        File(webRootDir, "RS232Terminal(Style 2).html"),
        File(webRootDir, "icon-192.png"),
        File(webRootDir, "icon-512.png"),
        File(webRootDir, "manifest.json"),
        File(webRootDir, "manifest-style2.json")
    )
    outputs.dirs(generatedWebAssetsDir, generatedWebResDir)

    doLast {
        val wwwOut = generatedWebAssetsDir.get().dir("www").asFile
        wwwOut.mkdirs()
        listOf(
            "index.html",
            "RS232Terminal.html",
            "RS232Terminal(Style 2).html",
            "icon-192.png",
            "icon-512.png",
            "manifest.json",
            "manifest-style2.json"
        ).forEach { name ->
            val src = File(webRootDir, name)
            if (src.exists()) {
                src.copyTo(File(wwwOut, name), overwrite = true)
            }
        }

        val drawableOut = generatedWebResDir.get().dir("drawable-nodpi").asFile
        drawableOut.mkdirs()
        val iconSrc = File(webRootDir, "icon-512.png")
        if (iconSrc.exists()) {
            iconSrc.copyTo(File(drawableOut, "ic_app_logo.png"), overwrite = true)
        }
    }
}

android {
    namespace = "com.dylan12.rs232terminal"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.dylan12.rs232terminal"
        minSdk = 24
        targetSdk = 34
        versionCode = 427
        versionName = "4.2.7"
    }

    signingConfigs {
        val ksPath = System.getenv("KEYSTORE_FILE")
        if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: "rs232key"
                keyPassword = System.getenv("KEY_PASSWORD") ?: ""
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(generatedWebAssetsDir)
            res.srcDir(generatedWebResDir)
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

tasks.named("preBuild") {
    dependsOn(syncWebAssets)
}

tasks.matching {
    it.name != "syncWebAssets" &&
        (it.name.contains("Assets") || it.name.contains("Resources") || it.name.contains("Lint"))
}.configureEach {
    dependsOn(syncWebAssets)
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.2")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("com.github.mik3y:usb-serial-for-android:3.9.0")
}
