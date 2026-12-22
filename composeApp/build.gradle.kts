import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.buildconfig)
}

compose.resources {
    packageOfResClass = "Krietiva.composeapp.generated.resources"
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
        iosTarget.compilerOptions {
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }
    }

    // Enable expect/actual classes feature
    sourceSets.all {
        languageSettings.optIn("kotlin.ExperimentalMultiplatform")
        languageSettings.optIn("kotlin.time.ExperimentalTime")
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation("androidx.work:work-runtime-ktx:2.12.0")
            implementation(libs.androidx.core.ktx)

            // Ktor Android engine
            implementation(libs.ktor.client.okhttp)

            // Koin Android
            implementation(libs.koin.android)

            // SQLDelight Android driver
            implementation(libs.sqldelight.android.driver)

            // Media3 ExoPlayer & Transformer
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.ui)
            implementation(libs.media3.datasource.okhttp)
            implementation(libs.media3.transformer)
            implementation(libs.media3.effect)

            // Security
            implementation(libs.security.crypto)
            
            // Biometric Authentication
            implementation("androidx.biometric:biometric:1.2.0-alpha05")
            
            // Fragment (required for BiometricPrompt)
            implementation("androidx.fragment:fragment-ktx:1.9.1")
            
            // Browser (for OAuth)
            implementation("androidx.browser:browser:1.10.0")
            
            // Location
            implementation(libs.play.services.location)

            // Coroutines Android
            implementation(libs.kotlinx.coroutines.android)

            // CameraX
            implementation("androidx.camera:camera-core:1.7.0")
            implementation("androidx.camera:camera-camera2:1.7.0")
            implementation("androidx.camera:camera-lifecycle:1.7.0")
            implementation("androidx.camera:camera-video:1.7.0")
            implementation("androidx.camera:camera-view:1.7.0")
            implementation("androidx.compose.material:material-icons-extended:1.7.8")
        }

        commonMain.dependencies {
            // Compose
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation("org.jetbrains.compose.material3:material3:${libs.versions.composeMultiplatform.get()}")
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            // Ktor Client
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.ktor.client.auth)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.client.websockets)

            // Koin DI
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            // Voyager Navigation
            implementation(libs.voyager.navigator)
            implementation(libs.voyager.tabNavigator)
            implementation(libs.voyager.transitions)
            implementation(libs.voyager.screenmodel)
            implementation(libs.voyager.koin)

            // Coil Image Loading
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)

            // SQLDelight
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)

            // Kotlinx
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.coroutines.core)

            // DataStore
            implementation(libs.datastore.preferences)

            // Kermit Logger
            implementation("co.touchlab:kermit:2.2.0")

            // FileKit - Cross Platform File Picker
            implementation("io.github.vinceglb:filekit-compose:0.8.8")
            
            // Image Cropper
            implementation("io.github.mr0xf00:easycrop:0.1.1")
        }

        iosMain.dependencies {
            // Ktor iOS engine
            implementation(libs.ktor.client.darwin)

            // SQLDelight native driver
            implementation(libs.sqldelight.native.driver)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotest.framework.engine)
            implementation(libs.kotest.assertions.core)
            implementation(libs.kotest.property)
        }
    }
}

sqldelight {
    databases {
        create("KrietivaDatabase") {
            packageName.set("com.krietiva.db")
            dialect("app.cash.sqldelight:sqlite-3-38-dialect:2.0.2")
        }
    }
}

buildConfig {
    packageName("com.krietiva.com")
    
    val localProps = Properties()
    val localPropsFile = project.rootProject.file("local.properties")
    if (localPropsFile.exists()) {
        localProps.load(localPropsFile.inputStream())
    }

    buildConfigField("String", "RAILWAY_URL", "\"${localProps.getProperty("RAILWAY_BASE_URL", "10.0.2.2:3000")}\"")
    buildConfigField("String", "GOOGLE_CLIENT_ID", "\"${localProps.getProperty("GOOGLE_CLIENT_ID", "")}\"")
    buildConfigField("String", "APPLE_CLIENT_ID", "\"${localProps.getProperty("APPLE_CLIENT_ID", "")}\"")
    buildConfigField("String", "TRANSACTION_SIGNING_SECRET", "\"${localProps.getProperty("TRANSACTION_SIGNING_SECRET", "dev-secret-key")}\"")
}

android {
    namespace = "com.krietiva.com"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.krietiva.com"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // Signing config — reads from krietiva-release.properties (DO NOT commit to VCS)
    val releasePropsFile = File(project.rootProject.rootDir, "krietiva-release.properties")
    if (releasePropsFile.exists()) {
        val releaseProps = Properties()
        releaseProps.load(FileInputStream(releasePropsFile))
        signingConfigs {
            create("release") {
                storeFile = file(releaseProps.getProperty("storeFile"))
                storePassword = releaseProps.getProperty("storePassword")
                keyAlias = releaseProps.getProperty("keyAlias")
                keyPassword = releaseProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            isMinifyEnabled = false
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releasePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    debugImplementation(libs.compose.uiTooling)
}

tasks.withType<com.android.build.gradle.internal.tasks.CheckAarMetadataTask>().configureEach {
    enabled = false
}
