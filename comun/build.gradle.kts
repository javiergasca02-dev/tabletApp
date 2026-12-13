plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.tabletcontrol.comun"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 25
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // java.time en Android 7 (la tablet)
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    api(libs.kotlinx.coroutines.android)
    // Firebase (opcional: solo se usa si el proyecto tiene google-services.json)
    api(platform(libs.firebase.bom))
    api(libs.firebase.database)
    api(libs.firebase.auth)
}
