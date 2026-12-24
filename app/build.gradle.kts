import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// See gradle.properties: iCloud leaves *.nosync folders alone.
layout.buildDirectory = rootProject.layout.projectDirectory.dir("build.nosync/app")

android {
    namespace = "io.github.ducanhdz208.knock"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "io.github.ducanhdz208.knock"
        minSdk = 33 // Liquid Glass bends light with AGSL shaders, which need Android 13.
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        androidResources.localeFilters += listOf("en", "vi")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Personal builds are signed with this Mac's debug key. Use your own key before publishing.
            signingConfig = signingConfigs.getByName("debug")
        }
        // Shrunk like the release, with the test hooks of the debug build: shows that R8 broke nothing.
        create("proof") {
            initWith(getByName("release"))
            applicationIdSuffix = ".proof"
        }
    }

    sourceSets.getByName("proof") {
        manifest.srcFile("src/debug/AndroidManifest.xml")
        kotlin.directories.add("src/debug/kotlin")
        res.directories.add("src/debug/res")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += listOf(
            "META-INF/{AL2.0,LGPL2.1,LICENSE*,NOTICE*,DEPENDENCIES,INDEX.LIST,*.version}",
            "META-INF/versions/**",
            "DebugProbesKt.bin",
            "kotlin-tooling-metadata.json",
        )
    }

    lint {
        // The two languages are kept in step by hand; a missing string should fail the check.
        error += "MissingTranslation"
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.backdrop)
    implementation(libs.kyant.shapes)
    implementation(libs.anthropic)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
