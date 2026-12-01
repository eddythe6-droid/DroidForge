plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.droidforge.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.droidforge.app"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val signingStorePath = System.getenv("DROIDFORGE_KEYSTORE_PATH").orEmpty()
    val signingStorePassword = System.getenv("DROIDFORGE_KEYSTORE_PASSWORD").orEmpty()
    val signingKeyAlias = System.getenv("DROIDFORGE_KEY_ALIAS").orEmpty()
    val signingKeyPassword = System.getenv("DROIDFORGE_KEY_PASSWORD").orEmpty()

    val hasStableSigning = listOf(
        signingStorePath, signingStorePassword, signingKeyAlias, signingKeyPassword
    ).all { it.isNotBlank() }

    signingConfigs {
        if (hasStableSigning) {
            create("stableDebug") {
                storeFile = file(signingStorePath)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (hasStableSigning) {
                signingConfig = signingConfigs.getByName("stableDebug")
            }
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":core-model"))
    implementation(project(":apk-inspector"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui-text")
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
