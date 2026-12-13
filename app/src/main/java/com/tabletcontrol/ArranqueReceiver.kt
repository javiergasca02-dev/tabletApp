package com.tabletcontrol

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Al reiniciar la tablet, actualizar la app o cambiar la hora: vuelve a programar el despertar. */
class ArranqueReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Despertador.programarSiguiente(context)
    }
}
