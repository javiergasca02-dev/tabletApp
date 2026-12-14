import java.util.Properties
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

    // normal = la app de siempre · dev = con tus datos (datos_personales.properties, no se sube a GitHub)
    flavorDimensions += "edicion"
    productFlavors {
        create("normal") {
            dimension = "edicion"
            camposPersonales(false)
        }
        create("dev") {
            dimension = "edicion"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            camposFirebase("com.tabletcontrol.movil") // mismo registro de Firebase que el móvil normal
            camposPersonales(true)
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
        isCoreLibraryDesugaringEnabled = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("capturas.dir", rootProject.file("capturas").absolutePath)
                it.maxHeapSize = "3g"
            }
        }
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
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // Capturas de pantalla automáticas (tools/capturas.sh)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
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

// ---- Versión developer: tus datos personales salen de datos_personales.properties (en la carpeta del
// proyecto, NUNCA se sube a GitHub: está en .gitignore). Sin el archivo, la versión dev compila igual, vacía.
fun com.android.build.api.dsl.VariantDimension.camposPersonales(dev: Boolean) {
    val p = Properties()
    val f = rootProject.file("datos_personales.properties")
    if (dev && f.exists()) f.reader(Charsets.UTF_8).use { p.load(it) }
    fun v(k: String) = (p.getProperty(k) ?: "").trim().replace("\\", "\\\\").replace("\"", "\\\"")
    buildConfigField("boolean", "DEV", dev.toString())
    buildConfigField("String", "DEV_FINANZAS_KEY", "\"${v("FINANZAS_KEY")}\"")
    buildConfigField("String", "DEV_FINANZAS_REPO", "\"${v("FINANZAS_REPO")}\"")
    buildConfigField("String", "DEV_GITHUB_TOKEN", "\"${v("GITHUB_TOKEN")}\"")
}

// ---- Robolectric (capturas): Android de prueba descargado por Gradle (se guarda en caché y se reintenta solo)
val robolectricSdk: Configuration by configurations.creating
dependencies { robolectricSdk("org.robolectric:android-all-instrumented:15-robolectric-13954326-i7") }
val prepararSdkPrueba = tasks.register<Copy>("prepararSdkPrueba") {
    from(robolectricSdk)
    into(layout.buildDirectory.dir("robolectric-sdk"))
}
tasks.withType<Test>().configureEach {
    dependsOn(prepararSdkPrueba)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric-sdk").get().asFile.absolutePath)
}
