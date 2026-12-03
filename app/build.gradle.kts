plugins {
    id("com.android.application")
    // AGP 9 provides Kotlin support itself (built-in Kotlin); the standalone
    // kotlin-android plugin is incompatible with the new DSL. The compose
    // compiler plugin below is a plain KGP subplugin and stays.
    id("org.jetbrains.kotlin.plugin.compose")
    // Crown-haptics shim for Xiaomi/OPPO/Huawei watches (Maven Central:
    // cc.star0.wear.lib:cnwearoverlay). The plugin rewrites Wear Compose +
    // View.performHapticFeedback call sites at build time, injects the
    // runtime JAR and the WearHapticFeedbackConstants stub, and carries its
    // own consumer R8 rules. All options default to on, so no cnWearOverlay
    // block is needed.
    id("cc.star0.wear.lib.cnwearoverlay") version "1.2.4"
}

android {
    namespace = "cc.star0.weardirtyfrag"
    // 37.1, not 37.0: the Compose 1.13 artifacts the BOM resolves fail
    // checkReleaseAarMetadata against android-37.0 ("requires ... version
    // 37.1 or later of the Android APIs"). The block form (AGP 8.13+) is
    // the supported way to express the minor API level.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "cc.star0.weardirtyfrag"
        // 31, not upstream's 32. The 32 came from upstream's initial commit and nothing here needs
        // it: nothing in the app calls an API above 31 (IpSecManager/UdpEncapsulationSocket are 28,
        // the device-protected storage context is 24, the two splash-screen theme attributes are 31,
        // and the log normaliser uses the Matcher overloads carried since the first API level - the
        // API 34 ones threw NoSuchMethodError below Android 14). So 12L-only was pure loss: it kept
        // every Android 12 phone out at install time for no reason.
        // This widens who can INSTALL, not who can root - the module table still bottoms out at
        // dfroot-android12-5.10.ko.
        minSdk = 31
        targetSdk = 37
        // The version pill and log header read these values through BuildConfig.
        // Release tags use v<versionName>; GitHub generates the release notes.
        versionCode = 46
        versionName = "1.29"

        ndk {
            // arm64-v8a: phones. armeabi-v7a: armv8l wearables (32-bit userspace
            // on the same 64-bit kernel; the kernel modules stay aarch64).
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        create("keystore") {
            // CI (Build workflow) exports KEYSTORE_FILE / KEYSTORE_PASSWORD /
            // KEY_ALIAS / KEY_PASSWORD decoded from the repo secrets
            // KEYSTORE_BASE64 + friends. Locally nothing is set and the upstream
            // dev credentials in keystore.jks (gitignored, README documents
            // generating it) still apply.
            storeFile = file(System.getenv("KEYSTORE_FILE") // absolute, or repo-root-relative
                    ?: "keystore.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "dirtyfrag"
            keyAlias = System.getenv("KEY_ALIAS") ?: "dirtyfrag"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "dirtyfrag"
        }
    }

    buildTypes {
        debug {
            // PR builds have no keystore secret and fall back to the default
            // debug key instead of failing on a missing store file.
            if (signingConfigs.getByName("keystore").storeFile?.exists() == true)
                signingConfig = signingConfigs.getByName("keystore")
        }
        release {
            signingConfig = signingConfigs.getByName("keystore")
            // R8 on: CI run 46784981782 once sat inside minifyReleaseWithR8 for
            // 2h45m, but that was the Gradle daemon thrashing GC on a default
            // heap, not the optimizer itself - gradle.properties now hands the
            // daemon 6g (run 46807520240's OutOfMemoryError confirmed the
            // starvation) and the build-weardirtyfrag job carries a 30-minute
            // timeout-minutes cap as the backstop. Shrinking matters here: the
            // material-icons-extended graph pulls in 10k+ generated icon
            // classes and most of them are unused.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // AGP 9 removed the old applicationVariants API; this is the replacement.
    androidComponents {
        onVariants { variant ->
            variant.outputs.forEach { output ->
                output.outputFileName.set("WearDirtyFrag.apk")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        checkReleaseBuilds = false
    }

    buildFeatures {
        // The UI is Compose now; the hand-written ActivityMainBinding is gone
        // with the XML layout it inflated.
        viewBinding = false
        // The version pill reads BuildConfig.VERSION_NAME, so it can never fall
        // behind versionName.
        buildConfig = true
        compose = true
    }

    sourceSets {
        getByName("main") {
            // jniLibs contains CMake sources, not prebuilt per-ABI libraries.
            // externalNativeBuild supplies the packaged native binaries.
            jniLibs.setSrcDirs(emptyList<String>())
        }
    }

    externalNativeBuild {
        cmake {
            path("src/main/jniLibs/CMakeLists.txt")
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.compose.navigation)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.wear.compose.ui.tooling)
}
