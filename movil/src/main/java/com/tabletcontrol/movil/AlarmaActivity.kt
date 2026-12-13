package com.tabletcontrol.movil

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pantalla de la alarma del móvil (aparece aunque el móvil esté bloqueado). */
class AlarmaActivity : ComponentActivity() {

    companion object {
        /** Para cerrarla desde el servicio cuando se apaga desde la notificación. */
        @Volatile var cerrar: (() -> Unit)? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        cerrar = { runOnUiThread { finish() } }
        val min = AlmacenMovil(this).config.posponerMin
        setContent {
            Column(
                Modifier.fillMaxSize().background(Color(0xFF0D1B2A)).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("⏰", fontSize = 64.sp)
                Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), fontSize = 88.sp, fontWeight = FontWeight.Light, color = Color.White)
                Text("La alarma de la tablet no se apagó", fontSize = 18.sp, color = Color(0xFFB0BEC5))
                Spacer(Modifier.height(48.dp))
                Button(
                    onClick = { ServicioAlarma.accion(this@AlarmaActivity, "APAGAR"); finish() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(96.dp)
                ) { Text("Apagar", fontSize = 30.sp, color = Color.White, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = { ServicioAlarma.accion(this@AlarmaActivity, "POSPONER"); finish() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F)),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(72.dp)
                ) { Text("Posponer $min min", fontSize = 22.sp, color = Color.White) }
            }
        }
    }

    override fun onDestroy() {
        if (cerrar != null) cerrar = null
        super.onDestroy()
    }
}
