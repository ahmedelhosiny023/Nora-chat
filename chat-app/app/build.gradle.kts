plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    // The package stays com.manzouma.app so the copied chat code and its R references are
    // untouched; the application id is different, so this installs beside the real app.
    namespace = "com.manzouma.app"
    // Pinned to the platform package that is actually published and installed: Google ships
    // android-37.0, 37.1 and 37.2, and there is no plain "android-37" package to resolve.
    compileSdkVersion("android-37.2")
    buildToolsVersion = "36.0.0"

    // The one signing key for this app, from here on. Before it, each build was signed with a
    // debug key the runner generated fresh, so each build had a new identity and the next APK
    // refused to install over the last one (INSTALL_FAILED_UPDATE_INCOMPATIBLE), which costs
    // him an uninstall and the app's files. keys/keystore.properties and keys/nora-release.jks
    // sit in this private repo on purpose: the key has to outlive every runner, and losing it
    // ends every future update.
    // Read as plain lines, not through java.util.Properties: inside this block `java` is Gradle's
    // own JavaPluginExtension, so the fully-qualified name does not resolve.
    val keyProps = rootProject.file("app/keys/keystore.properties")
        .takeIf { it.isFile }
        ?.readLines()
        ?.mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) null
            else trimmed.substringBefore("=").trim() to trimmed.substringAfter("=").trim()
        }
        ?.toMap()
        .orEmpty()
    signingConfigs {
        if (keyProps.isNotEmpty()) {
            create("nora") {
                storeFile = rootProject.file("app/keys/" + keyProps["storeFile"])
                storePassword = keyProps["storePassword"]
                keyAlias = keyProps["keyAlias"]
                keyPassword = keyProps["keyPassword"]
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    defaultConfig {
        applicationId = "com.manzouma.chat"
        minSdk = 33
        targetSdk = 37
        // Monotonic, from the commit count in CI (-PnoraVersionCode), so an update always sorts
        // above the build before it and installs over it instead of being refused as older.
        versionCode = (project.findProperty("noraVersionCode") as String?)?.toIntOrNull() ?: 1
        versionName = "0.1-chat-only"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // The worker's token never sits in the tree. A builder puts it in
        // ~/.gradle/gradle.properties as noraAppToken=... (or passes -PnoraAppToken=...),
        // and an unset property builds with an empty token, which the app reports plainly.
        val appToken = (project.findProperty("noraAppToken") as String?)
            ?.replace("\\", "\\\\")
            ?.replace("\"", "\\\"")
            .orEmpty()
        buildConfigField("String", "NORA_APP_TOKEN", "\"" + appToken + "\"")
        // One phone architecture: his phone is arm64, so the x86_64 libraries were only
        // weight in the download. Set here and not through splits - a splits block cannot sit
        // beside an ndk abiFilters list, which is what failed the earlier attempt.
        ndk {
            abiFilters.clear()
            abiFilters += listOf("arm64-v8a")
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            // The APK he installs is this one, so it is signed with the one permanent key.
            // A shrunk debug build is still small enough to send him.
            val shrink = (project.findProperty("chatShrink") as String?)?.toBoolean() ?: false
            isMinifyEnabled = shrink
            isShrinkResources = shrink
            signingConfig = signingConfigs.findByName("nora") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        release {
            // No R8 and no shrinking: this is the full build. Same one permanent key.
            isMinifyEnabled = false
            isShrinkResources = false
            isDebuggable = false
            signingConfig = signingConfigs.findByName("nora") ?: signingConfigs.getByName("debug")
        }
    }

    lint {
        // Lint is not part of building this preview: it needs more memory than this
        // machine has, and nothing here ships to a store.
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    // The background loop: Android's own scheduler, so work still runs while he sleeps.
    implementation(libs.work.runtime)
    implementation(libs.androidx.exifinterface)
    // The voice runs on the phone: the model's own graph, through ONNX Runtime.
    implementation(libs.onnxruntime.android)

    // The words inside a picture, on the phone, offline: no key and nothing uploaded.
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation(libs.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    // The same graph on this machine, so a sample can be made and heard without a phone.
    testImplementation(libs.onnxruntime.desktop)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

tasks.withType<Test>().configureEach {
    maxHeapSize = "900m"
    // The test executor talks to Gradle over a local socket; on machines where
    // IPv6 loopback is cut, that handshake dies and every test run fails.
    jvmArgs("-Djava.net.preferIPv4Stack=true")
}
