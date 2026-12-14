plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// App del móvil: configura el panel, alarma de respaldo y aviso de llamadas.
android {
    namespace = "com.tabletcontrol.movil"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.tabletcontrol.movil"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        camposFirebase("com.tabletcontrol.movil")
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
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // Escanear el QR de la tablet
    implementation(libs.zxing.embedded)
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
    implementation(libs.androidx.lifecycle.runtime.compose)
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
