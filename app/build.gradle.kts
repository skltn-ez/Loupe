plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.sira.loupe"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.sira.loupe"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 4
        versionName = "0.6"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = providers.gradleProperty("LOUPE_STORE_FILE").orNull
            val storePass = providers.gradleProperty("LOUPE_STORE_PASSWORD").orNull
            val keyAl = providers.gradleProperty("LOUPE_KEY_ALIAS").orNull
            val keyPass = providers.gradleProperty("LOUPE_KEY_PASSWORD").orNull
            if (storeFilePath == null || storePass == null ||
                keyAl == null || keyPass == null
            ) {
                throw GradleException(
                    "Release signing properties missing. Set LOUPE_STORE_FILE, " +
                        "LOUPE_STORE_PASSWORD, LOUPE_KEY_ALIAS and LOUPE_KEY_PASSWORD " +
                        "in ~/.gradle/gradle.properties"
                )
            }
            val resolvedStoreFile = file(storeFilePath).let {
                if (it.exists()) {
                    it
                } else {
                    rootProject.file(storeFilePath)
                }
            }
            storeFile = resolvedStoreFile
            storePassword = storePass
            keyAlias = keyAl
            keyPassword = keyPass
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.telephoto.zoomable.image.coil3)
    implementation(libs.telephoto.zoomable)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.transformer)
    implementation(libs.media3.effect)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.mlkit.text)
    implementation(libs.mlkit.devanagari)
    implementation(libs.mlkit.barcode)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
