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
            buildConfigField("boolean", "V3", "false")
            buildConfigField("int", "PUERTO", "8765")
            camposFirebase("com.tabletcontrol")
            resValue("string", "app_name", "Panel")
        }
        create("v2") {
            dimension = "edicion"
            applicationIdSuffix = ".v2"
            versionNameSuffix = "-v2"
            buildConfigField("boolean", "V2", "true")
            buildConfigField("boolean", "V3", "false")
            buildConfigField("int", "PUERTO", "8766")
            camposFirebase("com.tabletcontrol.v2")
            resValue("string", "app_name", "Panel v2")
        }
        // v3 = "Panel de casa": v2 + tarjetas a elegir, notas de casa, lista de la compra,
        // temporizadores, sonidos para dormir y marco de fotos (ver VISION_V3.md)
        create("v3") {
            dimension = "edicion"
            applicationIdSuffix = ".v3"
            versionNameSuffix = "-v3"
            buildConfigField("boolean", "V2", "true")
            buildConfigField("boolean", "V3", "true")
            buildConfigField("int", "PUERTO", "8767")
            camposFirebase("com.tabletcontrol.v3")
            resValue("string", "app_name", "Panel de casa")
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
    // QR para emparejar el móvil (v3)
    implementation(libs.zxing.core)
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

// ---- Firebase: lee google-services.json (si existe) y pasa sus datos a BuildConfig ----
// Sin el archivo la app compila y funciona igual (solo por la wifi de casa).
@Suppress("UNCHECKED_CAST")
fun datosFirebase(json: File, paquete: String): Map<String, String> {
    if (!json.exists()) return emptyMap()
    val j = groovy.json.JsonSlurper().parse(json) as Map<String, Any?>
    val info = j["project_info"] as? Map<String, Any?> ?: return emptyMap()
    val clientes = j["client"] as? List<Map<String, Any?>> ?: return emptyMap()
    val c = clientes.firstOrNull {
        val ci = it["client_info"] as? Map<String, Any?>
        val aci = ci?.get("android_client_info") as? Map<String, Any?>
        aci?.get("package_name") == paquete
    } ?: return emptyMap()
    val appId = (c["client_info"] as Map<String, Any?>)["mobilesdk_app_id"] as String
    val clave = ((c["api_key"] as List<Map<String, Any?>>).first())["current_key"] as String
    val proyecto = info["project_id"] as String
    val url = (info["firebase_url"] as String?) ?: "https://$proyecto-default-rtdb.europe-west1.firebasedatabase.app"
    return mapOf("FB_APP_ID" to appId, "FB_API_KEY" to clave, "FB_PROJECT_ID" to proyecto, "FB_DB_URL" to url)
}

fun com.android.build.api.dsl.VariantDimension.camposFirebase(paquete: String) {
    val m = datosFirebase(file("google-services.json"), paquete)
    listOf("FB_APP_ID", "FB_API_KEY", "FB_PROJECT_ID", "FB_DB_URL").forEach { k ->
        buildConfigField("String", k, "\"${m[k] ?: ""}\"")
    }
}
