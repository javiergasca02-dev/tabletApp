package com.tabletcontrol.comun

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.json.JSONObject

/**
 * Firebase (Realtime Database): para que el móvil y la tablet se hablen aunque no estéis en la misma wifi.
 *
 * Estructura (todo bajo un código secreto que crea el móvil y comparte con la tablet por la wifi):
 *   /paneles/{codigo}/config   ConfigPanel (texto JSON)      móvil -> tablet
 *   /paneles/{codigo}/estado   estado de la tablet (JSON)    tablet -> móvil
 *   /paneles/{codigo}/orden    orden puntual (JSON)          móvil -> tablet  {"tipo":"despertar"|"aviso"|"actualizar", ...}
 *
 * Si la app se compiló sin google-services.json, [activa] es false y no se hace nada (todo va por wifi).
 */
object Nube {
    @Volatile var activa = false
        private set
    @Volatile var error: String = ""
        private set
    private var urlBase = ""

    /** Arranca Firebase con los datos de BuildConfig. Devuelve si está disponible. */
    fun iniciar(context: Context, apiKey: String, appId: String, proyecto: String, url: String): Boolean {
        if (activa) return true
        if (apiKey.isBlank() || appId.isBlank()) { error = "Sin google-services.json"; return false }
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder().setApiKey(apiKey).setApplicationId(appId)
                        .setProjectId(proyecto).setDatabaseUrl(url).build()
                )
            }
            urlBase = url
            FirebaseAuth.getInstance().signInAnonymously()
                .addOnFailureListener { error = "No se pudo entrar en Firebase: activa el acceso Anónimo (${it.message?.take(60)})" }
            activa = true
            true
        } catch (e: Exception) {
            error = "Firebase no arrancó: ${e.message?.take(80)}"
            false
        }
    }

    private fun raiz(codigo: String): DatabaseReference? =
        if (!activa || codigo.length < 16) null
        else runCatching { FirebaseDatabase.getInstance(urlBase).getReference("paneles").child(codigo) }.getOrNull()

    /** Ejecuta [f] cuando haya sesión (anónima) iniciada. */
    private fun conSesion(f: () -> Unit) {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) { f(); return }
        auth.signInAnonymously().addOnSuccessListener { f() }
            .addOnFailureListener { error = "Firebase: activa el acceso Anónimo (${it.message?.take(60)})" }
    }

    fun escribir(codigo: String, rama: String, json: JSONObject) {
        val r = raiz(codigo) ?: return
        conSesion { r.child(rama).setValue(json.toString()) }
    }

    /** Escucha una rama; devuelve una función para dejar de escuchar. */
    fun escuchar(codigo: String, rama: String, alCambiar: (JSONObject) -> Unit): () -> Unit {
        val r = raiz(codigo)?.child(rama) ?: return {}
        val l = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val v = s.getValue(String::class.java) ?: return
                runCatching { JSONObject(v) }.getOrNull()?.let(alCambiar)
            }
            override fun onCancelled(e: DatabaseError) { error = "Firebase: ${e.message.take(80)}" }
        }
        conSesion { r.addValueEventListener(l) }
        return { r.removeEventListener(l) }
    }

    /** Un código largo y aleatorio: quien no lo conozca no puede leer ni escribir. */
    fun codigoNuevo(): String = java.util.UUID.randomUUID().toString().replace("-", "") +
        java.util.UUID.randomUUID().toString().replace("-", "").take(8)
}
