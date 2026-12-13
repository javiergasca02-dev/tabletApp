package com.tabletcontrol

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Recibe la alarma programada y enciende el panel. */
class DespertarReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Despertador.ACCION_DESPERTAR) return
        val prueba = intent.getBooleanExtra(Despertador.EXTRA_PRUEBA, false)
        val minutos = if (prueba) 2 else PanelPrefs(context).minutosDespierto
        Despertador.despertarPantalla(context, minutos)
        if (!prueba) Despertador.programarSiguiente(context)
    }
}
