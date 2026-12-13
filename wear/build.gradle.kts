import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Same key as the phone app (keystore.properties or the environment): the Data Layer only links apps that have the
// same application id and the same signature.
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(env: String, key: String): String? = System.getenv(env) ?: keystoreProps.getProperty(key)

android {
    namespace = "org.openrun.wear"
    compileSdk = 37

    defaultConfig {
        // the same id as the phone app: that is how the watch and the phone find each other
        applicationId = "org.openrun.app"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.2.0-montre"
    }

    signingConfigs {
        val storeFile = signingValue("OPENRUN_KEYSTORE_FILE", "storeFile")
        if (storeFile != null) {
            create("release") {
                this.storeFile = file(storeFile)
                storePassword = signingValue("OPENRUN_KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signingValue("OPENRUN_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("OPENRUN_KEY_PASSWORD", "keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // pairs with the debug phone app (org.openrun.app.debug)
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":link"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.compose.navigation)
    implementation(libs.androidx.wear)
    implementation(libs.androidx.wear.remote.interactions)
    implementation(libs.androidx.fragment)

    implementation(libs.androidx.health.services)
    implementation(libs.androidx.wear.ongoing)
    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.wear.protolayout)
    implementation(libs.androidx.wear.protolayout.expression)
    implementation(libs.androidx.concurrent.futures)
}
