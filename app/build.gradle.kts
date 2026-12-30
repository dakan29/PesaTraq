import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.openui)
}

android {
    namespace = "ke.pesatrack.app"
    compileSdk = 37

    val signingPropertiesFile = rootProject.file("local.properties")
    val signingProperties = Properties().apply {
        if (signingPropertiesFile.isFile) {
            signingPropertiesFile.inputStream().use { load(it) }
        }
    }
    fun signingValue(name: String): String? =
        providers.environmentVariable(name).orNull?.takeIf(String::isNotBlank)
            ?: signingProperties.getProperty(name)?.takeIf(String::isNotBlank)

    val releaseStoreFile = signingValue("PESATRAQ_RELEASE_STORE_FILE")
    val releaseStorePassword = signingValue("PESATRAQ_RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = signingValue("PESATRAQ_RELEASE_KEY_ALIAS")
    val releaseKeyPassword = signingValue("PESATRAQ_RELEASE_KEY_PASSWORD")
    val signingValues = listOf(
        releaseStoreFile,
        releaseStorePassword,
        releaseKeyAlias,
        releaseKeyPassword
    )
    val configuredSigning = listOf(
        releaseStoreFile,
        releaseStorePassword,
        releaseKeyAlias,
        releaseKeyPassword
    ).all { !it.isNullOrBlank() }
    require(configuredSigning || signingValues.all { it.isNullOrBlank() }) {
        "Release signing is partially configured. Set all PESATRAQ_RELEASE_* values in local.properties or the environment."
    }

    if (configuredSigning) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV3Signing = true
            }
        }
    }

    defaultConfig {
        applicationId = "ke.pesatrack.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 9
        versionName = "1.8"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "PLAY_BUILD", "false")
    }

    // ABI splits for GitHub-distributed release APKs: ship a universal APK for every
    // device and a lean arm64 build for modern phones. AGP emits multiple shrunk
    // resource files when splits are enabled during an AAB build, so disable splits
    // when the requested task is bundlePlay. Play delivers ABIs server-side from the AAB.
    val buildingPlayBundle = gradle.startParameter.taskNames.any {
        it.contains("bundlePlay", ignoreCase = true)
    }
    splits {
        abi {
            isEnable = !buildingPlayBundle
            reset()
            include("arm64-v8a")
            isUniversalApk = true
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }

    buildTypes {
        getByName("release") {
            if (configuredSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            buildConfigField("boolean", "PLAY_BUILD", "false")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // Google Play distribution: Play delivers updates, so the GitHub APK self-updater,
        // its install/network permissions, FileProvider and package-archive query are excluded.
        create("play") {
            initWith(getByName("release"))
            buildConfigField("boolean", "PLAY_BUILD", "true")
            matchingFallbacks += listOf("release")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

openui {
    library = "AppLibrary"
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.work.runtime.ktx)
    ksp(libs.hilt.compiler)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.json)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
