plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.tabletcontrol"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.tabletcontrol"
        minSdk = 25
        targetSdk = 37
        versionCode = 2
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Dos versiones instalables a la vez para compararlas:
    //  v1 = lo que hemos hablado · v2 = v1 + extras (ver cambios_propuestos_v2.txt)
    // En Android Studio: pestaña "Build Variants" -> v1Debug o v2Debug.
    flavorDimensions += "edicion"
    productFlavors {
        create("v1") {
            dimension = "edicion"
            buildConfigField("boolean", "V2", "false")
            buildConfigField("int", "PUERTO", "8765")
            resValue("string", "app_name", "Panel")
        }
        create("v2") {
            dimension = "edicion"
            applicationIdSuffix = ".v2"
            versionNameSuffix = "-v2"
            buildConfigField("boolean", "V2", "true")
            buildConfigField("int", "PUERTO", "8766")
            resValue("string", "app_name", "Panel v2")
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // java.time en Android 7 (la tablet)
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
}

dependencies {
    implementation(project(":comun"))
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
