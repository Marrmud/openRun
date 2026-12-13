plugins {
    alias(libs.plugins.android.library)
}

// What the watch and the phone send each other through the Wear OS Data Layer. Both apps use it, so the two
// sides always speak the same version.
android {
    namespace = "org.openrun.link"
    compileSdk = 37
    defaultConfig { minSdk = 29 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core"))
    api(libs.play.services.wearable)
    api(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.coroutines.android)
}
