package com.tabletcontrol.comun

import java.net.HttpURLConnection
import java.net.URL

/**
 * Datos personales de la versión developer (salen de datos_personales.properties al compilar; en las
 * versiones normales están vacíos). Se usan solo si no has puesto otra cosa en los ajustes.
 */
object Personal {
    var claveFinanzas: String = ""
    var repoFinanzas: String = ""
    var tokenGithub: String = ""

    fun clave(cfg: ConfigPanel) = cfg.claveFinanzas.ifBlank { claveFinanzas }
    fun repo(cfg: ConfigPanel) = repoFinanzas.ifBlank { cfg.repoFinanzas }.ifBlank { cfg.repoFinanzas }

    /**
     * Lanza el análisis de finanzas_app en GitHub Actions (como «Analizar ahora» de la app).
     * Hace falta un token de GitHub con permiso «Actions: lectura y escritura» en ese repositorio.
     * Devuelve null si ha ido bien o el motivo del fallo.
     */
    fun lanzarAnalisis(repo: String, token: String): String? = try {
        val c = URL("https://api.github.com/repos/$repo/actions/workflows/backend.yml/dispatches").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 15_000; c.readTimeout = 15_000
            c.setRequestProperty("Authorization", "Bearer $token")
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            c.setRequestProperty("User-Agent", "PanelTablet")
            c.outputStream.use { it.write("{\"ref\":\"main\"}".toByteArray()) }
            when (val code = c.responseCode) {
                204 -> null
                401, 403 -> "GitHub no acepta el token (código $code): ¿tiene permiso de Actions?"
                404 -> "No encuentro el repositorio o el flujo backend.yml"
                else -> "GitHub respondió $code"
            }
        } finally { c.disconnect() }
    } catch (e: Exception) {
        "Sin conexión con GitHub"
    }
}
