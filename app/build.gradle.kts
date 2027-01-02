import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.creamini.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.emilia06120878.creamini"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.1.5"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val localProps = Properties().apply {
                val lp = rootProject.file("local.properties")
                if (lp.exists()) lp.inputStream().use { load(it) }
            }
            val signingPropsPath = System.getenv("CREAMINI_SIGNING_PROPS")
                ?: localProps.getProperty("signing.properties.path")
            val signingPropsFile = signingPropsPath?.takeIf { it.isNotBlank() }?.let { file(it) }
            val envKsPath = System.getenv("CREAMINI_KEYSTORE_PATH")
            if (!envKsPath.isNullOrBlank() && file(envKsPath).exists()) {
                signingConfig = signingConfigs.create("release") {
                    storeFile = file(envKsPath)
                    storePassword = System.getenv("CREAMINI_KEYSTORE_PASSWORD") ?: ""
                    keyAlias = System.getenv("CREAMINI_KEY_ALIAS") ?: ""
                    keyPassword = System.getenv("CREAMINI_KEY_PASSWORD") ?: ""
                }
            } else if (signingPropsFile != null && signingPropsFile.exists()) {
                val props = Properties().apply {
                    signingPropsFile.inputStream().use { load(it) }
                }
                val ksFile = file(props.getProperty("storeFile", ""))
                if (ksFile.exists()) {
                    signingConfig = signingConfigs.create("release") {
                        storeFile = ksFile
                        storePassword = props.getProperty("storePassword", "")
                        keyAlias = props.getProperty("keyAlias", "")
                        keyPassword = props.getProperty("keyPassword", "")
                    }
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:lunar"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3.windowsize)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.work.runtime.ktx)
    implementation(libs.room.runtime)
    implementation(libs.biometric)
    implementation(libs.webkit)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
