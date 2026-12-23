plugins {
    id("com.android.application")
}

android {
    namespace = "com.j4k.justedit"
    // AGP 9.1.1 + current AndroidX/Sora AAR metadata need a newer
    // compileSdk than 35 (LeafHost builds on the same runner with 37).
    compileSdk = 37

    defaultConfig {
        applicationId = "com.j4k.justedit"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.1"
    }

    // Permanent signing when CI provides a keystore; otherwise the first
    // builds are debug-signed (see README: a permanent keystore must be
    // set before public release, and switching signature needs reinstall).
    val ksPath = System.getenv("KEYSTORE_PATH")
    if (!ksPath.isNullOrBlank()) {
        signingConfigs {
            create("permanent") {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            if (!ksPath.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("permanent")
            } else {
                // No permanent keystore yet: sign with the debug key so
                // the release APK is installable (app-release.apk, not
                // app-release-unsigned.apk). Switching to the permanent
                // keystore later requires one uninstall/reinstall.
                signingConfig = signingConfigs.getByName("debug")
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        // Required by Sora language-textmate below API 33.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/*.SF",
                "META-INF/*.DSA",
                "META-INF/*.RSA"
            )
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    // Sora Editor engine (LGPL-2.1). Pure Java, no native code in these
    // modules (Joni regex, no oniguruma-native), so one universal APK.
    implementation("io.github.rosemoe:editor:0.24.4")
    implementation("io.github.rosemoe:language-textmate:0.24.4")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}
