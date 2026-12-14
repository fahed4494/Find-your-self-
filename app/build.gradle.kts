import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing secrets live OUTSIDE the project (private/signing.properties
// next to the project folder, or env vars). Nothing secret is in source.
val signingProps = Properties().apply {
    val f = rootProject.file("../private/signing.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(key: String, env: String): String? =
    System.getenv(env) ?: signingProps.getProperty(key)

android {
    namespace = "com.findyourself.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.findyourself.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1008
        versionName = "0.1.7"
    }

    // Two flavors, same applicationId so Full Shield upgrades Core in
    // place and keeps data. Full versionCode = Core + 1000, so Full can
    // always install over Core, and Core can never silently downgrade a
    // Full install. Future releases bump the base code for both.
    flavorDimensions += "shield"
    productFlavors {
        create("core") {
            dimension = "shield"
            versionCode = 7
            versionName = "0.1.7-core"
            buildConfigField("boolean", "FULL_SHIELD", "false")
            buildConfigField("boolean", "USE_PLATFORM_LOGOS", "true")
        }
        create("full") {
            dimension = "shield"
            versionCode = 1008
            versionName = "0.1.7"
            buildConfigField("boolean", "FULL_SHIELD", "true")
            buildConfigField("boolean", "USE_PLATFORM_LOGOS", "true")
        }
        // F-Droid build: same Accessibility shield, but no trademarked
        // platform logos (original glyph badges instead) and no
        // AI-generated block-screen images (original GPL vector scenes
        // in src/fdroid/res/drawable/block_*.xml, same resource names
        // and picker choices as full) so the published source tree and
        // APK are fully free/libre. F-Droid signs with its own key.
        create("fdroid") {
            dimension = "shield"
            versionCode = 1008
            versionName = "0.1.7"
            buildConfigField("boolean", "FULL_SHIELD", "true")
            buildConfigField("boolean", "USE_PLATFORM_LOGOS", "false")
        }
    }

    // Block-screen artwork lives per flavor under the same resource
    // names (R.drawable.block_*): full keeps the AI-generated WebP
    // images Fahed chose for direct builds (src/full/res, git-ignored,
    // never published); fdroid ships original vector scenes instead
    // (src/fdroid/res). Core shares full's resources so the internal
    // no-Accessibility build keeps the exact same images as full.
    // Building full/core from the public repo therefore needs those
    // local image files present; the fdroid flavor builds standalone.
    sourceSets {
        getByName("core") {
            res.srcDirs("src/core/res", "src/full/res")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            val storeFilePath = signingValue("storeFile", "FYS_KEYSTORE")
            if (storeFilePath != null) {
                storeFile = file(storeFilePath)
                storePassword = signingValue("storePassword", "FYS_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "FYS_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "FYS_KEY_PASSWORD")
            }
            // Modern schemes only; minSdk 26 does not need v1 (JAR) signing.
            enableV1Signing = false
            enableV2Signing = true
            enableV3Signing = true
            enableV4Signing = false
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Sign only where the local keystore is configured (direct
            // builds). From the public source (F-Droid) there is no
            // keystore: build unsigned and let F-Droid sign with its
            // own key instead of failing at packaging.
            if (signingValue("storeFile", "FYS_KEYSTORE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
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

dependencies {
    testImplementation("junit:junit:4.13.2")
}
