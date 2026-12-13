package com.tabletcontrol.movil

import android.Manifest
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import com.tabletcontrol.comun.EstadoLlamada
import com.tabletcontrol.comun.Llamada
import org.json.JSONArray
import org.json.JSONObject

/**
 * Llamadas: el móvil suena como siempre (o no, si está en "No molestar"), y la tablet
 * se enciende y enseña quién llama. Si no lo coges, queda como llamada perdida en el panel.
 */
class ReceptorLlamadas : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val alm = AlmacenMovil(context)
        if (!alm.config.avisarLlamadas) return
        val estado = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val numero = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
        val anterior = alm.estadoTelefono
        // Android manda el evento dos veces (con y sin número): se ignora el repetido sin número
        if (estado == anterior && numero.isBlank()) return

        val llamada: Llamada? = when (estado) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                val nombre = if (numero.isNotBlank()) nombreContacto(context, numero) else ""
                if (numero.isNotBlank()) { alm.ultimoNumero = numero; alm.ultimoLlamante = nombre }
                Llamada(EstadoLlamada.SONANDO, nombre.ifBlank { alm.ultimoLlamante.takeIf { estado == anterior }.orEmpty() }, numero, System.currentTimeMillis())
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK ->
                if (anterior == TelephonyManager.EXTRA_STATE_RINGING) Llamada(EstadoLlamada.EN_CURSO, alm.ultimoLlamante, alm.ultimoNumero, System.currentTimeMillis()) else null
            TelephonyManager.EXTRA_STATE_IDLE ->
                if (anterior == TelephonyManager.EXTRA_STATE_RINGING) {
                    // De "sonando" a "colgado" sin descolgar: perdida
                    anotarPerdida(context, alm.ultimoLlamante.ifBlank { alm.ultimoNumero })
                    Llamada(EstadoLlamada.PERDIDA, alm.ultimoLlamante, alm.ultimoNumero, System.currentTimeMillis())
                } else if (anterior == TelephonyManager.EXTRA_STATE_OFFHOOK) {
                    Llamada(EstadoLlamada.COLGADA, "", "", System.currentTimeMillis())
                } else null
            else -> null
        }
        alm.estadoTelefono = estado
        if (llamada == null) return
        val res = goAsync()
        Thread {
            try { Conexion.enviar(context, "/llamada", llamada.toJson()) } finally { res.finish() }
        }.start()
    }

    private fun nombreContacto(context: Context, numero: String): String {
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return ""
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(numero))
        return runCatching {
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else ""
            }
        }.getOrNull().orEmpty()
    }

    private fun anotarPerdida(context: Context, quien: String) {
        val alm = AlmacenMovil(context)
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if (h in 9..21) return  // solo cuentan para el resumen de la noche
        val n = alm.nocheJson()
        val a = n.optJSONArray("llamadasPerdidas") ?: JSONArray()
        a.put(quien.ifBlank { "Número oculto" } + " (" + java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date()) + ")")
        n.put("llamadasPerdidas", a)
        if (!n.has("desde")) n.put("desde", System.currentTimeMillis())
        alm.guardarNoche(n)
    }
}

/**
 * v2 · "Mientras dormías": cuenta las notificaciones que llegan de noche (por app)
 * para enseñarlas en la tablet por la mañana. Solo guarda el nombre de la app y cuántas;
 * nunca el contenido de los mensajes. Requiere activar "Acceso a notificaciones".
 */
class OyenteNotificaciones : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val alm = AlmacenMovil(this)
        if (!alm.resumenNoche) return
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if (h in 9..21) return
        val n = sbn.notification ?: return
        if (sbn.isOngoing || sbn.packageName == packageName) return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val cat = n.category
        if (cat == Notification.CATEGORY_CALL || cat == Notification.CATEGORY_ALARM || cat == Notification.CATEGORY_SERVICE ||
            cat == Notification.CATEGORY_PROGRESS || cat == Notification.CATEGORY_TRANSPORT || cat == Notification.CATEGORY_SYSTEM) return
        val app = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        }.getOrDefault(sbn.packageName.substringAfterLast('.'))
        val noche = alm.nocheJson()
        val m = noche.optJSONObject("mensajes") ?: JSONObject()
        m.put(app, m.optInt(app, 0) + 1)
        noche.put("mensajes", m)
        if (!noche.has("desde")) noche.put("desde", System.currentTimeMillis())
        alm.guardarNoche(noche)
    }
}
