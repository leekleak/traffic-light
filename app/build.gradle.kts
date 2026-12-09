import com.mikepenz.aboutlibraries.plugin.DuplicateMode
import com.mikepenz.aboutlibraries.plugin.DuplicateRule

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room3)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.aboutLibraries)
    alias(libs.plugins.koin)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-XXLanguage:+PropertyParamAnnotationDefaultTargetMode")
    }
}

android {
    namespace = "com.leekleak.trafficlight"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.leekleak.trafficlight"
        minSdk = 28
        targetSdk = 37
        versionCode = 59
        versionName = "4.0-beta1"
        base.archivesName = "$namespace-$versionName"
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }
    flavorDimensions += "version"
    productFlavors {
        create("full") {
            dimension = "version"
            buildConfigField("Boolean", "SHIZUKU", "true")
            buildConfigField("Boolean", "IPERF", "true")
        }
        create("play") {
            dimension = "version"
            buildConfigField("Boolean", "SHIZUKU", "false")
            buildConfigField("Boolean", "IPERF", "true")
        }
        create("lite") {
            dimension = "version"
            buildConfigField("Boolean", "SHIZUKU", "false")
            buildConfigField("Boolean", "IPERF", "false")
            applicationId = "com.leekleak.trafficlight.lite"
        }
    }
    sourceSets {
        getByName("full").kotlin.srcDir("src/iperf/java")
        getByName("play").kotlin.srcDir("src/iperf/java")
    }
    androidResources {
        generateLocaleConfig = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    dependenciesInfo {
        // Disables dependency metadata when building APKs.
        includeInApk = false
        // Disables dependency metadata when building Android App Bundles.
        includeInBundle = false
    }
    lint {
        abortOnError = false
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        dex {
            useLegacyPackaging = true
        }
        resources {
            excludes += listOf(
                "META-INF/**/LICENSE.txt",
                "META-INF/*.version",
                "kotlin/**",
                "DebugProbesKt.bin",
            )
        }
    }

    ndkVersion = "30.0.16248370" // Match with version in iperfIntegration
}

androidComponents {
    beforeVariants { variant ->
        val isProfileVariant = variant.buildType?.startsWith("benchmark") == true ||
            variant.buildType?.startsWith("nonMinified") == true
        // only full flavor is used for baseline profiles
        if (isProfileVariant && variant.flavorName != "full") {
            variant.enable = false
        }
    }
}

aboutLibraries {
    library {
        duplicationMode = DuplicateMode.MERGE
        duplicationRule = DuplicateRule.GROUP
    }
}

baselineProfile {
    // Baseline generated for full flavor, but should be good for others too.
    mergeIntoMain = true
    saveInSrc = true
}


dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.material3)

    implementation(libs.kotlinx.serialization.json)

    implementation(project.dependencies.platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.compose.navigation3)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.koin.annotations)

    implementation(libs.androidx.lifecycle.service)

    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)

    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.appstate.transform)

    implementation(libs.timber)

    implementation(libs.coil.compose)

    implementation(libs.androidx.room3.runtime)
    ksp(libs.androidx.room3.compiler)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.preview)

    /**
     * Not actually used explicitly, however it is used by glance widgets.
     * The problem is that the version that the latest glance widget release uses is 2.7.1
     * which _for some reason_ breaks after R8.
     *
     * Without this manual import the widget still works fine on debug but on release it never loads
     * throwing WorkManager errors into the logs.
     *
     * Really, really stupid and I hope I'll be able to remove this some time in the future.
     */
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.haze)
    implementation(libs.haze.blur)

    "playImplementation"(libs.review)
    "playImplementation"(libs.review.ktx)
    "playImplementation"(project(":iperfIntegration"))

    "fullImplementation"(project(":shizukuIntegration"))
    "fullImplementation"(project(":iperfIntegration"))

    implementation(libs.aboutlibraries.core)
    implementation(libs.aboutlibraries.compose.core)

    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
