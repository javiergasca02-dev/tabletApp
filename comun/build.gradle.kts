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
    }
}

dependencies {
    // Sin dependencias: usa org.json y java.net de Android
}
