import java.util.Properties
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
            camposPersonales(false)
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
            camposPersonales(false)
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
            camposPersonales(false)
            resValue("string", "app_name", "Panel de casa")
        }
        // dev = la última versión (v3) con TUS datos (datos_personales.properties, que no se sube a GitHub):
        // clave de finanzas puesta y lanza el análisis de finanzas_app cada 30 min (GitHub casi no lo hace solo).
        // Se instala aparte (com.tabletcontrol.dev) y escucha en el puerto 8768.
        create("dev") {
            dimension = "edicion"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            buildConfigField("boolean", "V2", "true")
            buildConfigField("boolean", "V3", "true")
            buildConfigField("int", "PUERTO", "8768")
            camposFirebase("com.tabletcontrol.v3") // usa el registro de Firebase de v3 (mismo proyecto)
            camposPersonales(true)
            resValue("string", "app_name", "Panel dev")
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
    // Capturas de pantalla automáticas (tools/capturas.sh)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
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
