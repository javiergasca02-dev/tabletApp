package com.tabletcontrol.movil
import android.Manifest
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.comun.Alarmas
import com.tabletcontrol.comun.AlarmaDia
import com.tabletcontrol.comun.Aviso
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.DIAS_ORDEN
import com.tabletcontrol.comun.Destino
import com.tabletcontrol.comun.EstadoLlamada
import com.tabletcontrol.comun.Llamada
import com.tabletcontrol.comun.Lugar
import com.tabletcontrol.comun.Modo
import com.tabletcontrol.comun.NOMBRE_DIA
import com.tabletcontrol.comun.Nube
import com.tabletcontrol.comun.Recordatorio
import com.tabletcontrol.comun.horaTexto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Configuración de "hooks" de Claude Code que avisa a la tablet. */
fun hooksClaude(url: String): String {
    val q = "\\\""   // comilla escapada dentro del JSON: \"
    fun cmd(campos: String) = "curl -s -m 2 -X POST $url/claude -d '{$campos}' >/dev/null 2>&1 || true"
    fun par(k: String, v: String) = "$q$k$q:$q$v$q"
    val trabajando = cmd(par("estado", "trabajando") + "," + par("tarea", "Nueva petición"))
    val paso = cmd(par("estado", "trabajando"))
    val espera = cmd(par("estado", "esperando") + "," + par("tarea", "Claude necesita tu respuesta"))
    val fin = cmd(par("estado", "terminado") + "," + par("tarea", "Ha terminado"))
    fun h(evento: String, c: String) = "    \"$evento\": [{\"hooks\": [{\"type\": \"command\", \"command\": \"$c\"}]}]"
    return listOf(
        "{",
        "  \"hooks\": {",
        h("UserPromptSubmit", trabajando) + ",",
        h("PreToolUse", paso) + ",",
        h("Notification", espera) + ",",
        h("Stop", fin),
        "  }",
        "}"
    ).joinToString("\n")
}

@Composable
fun EditorDestino(d: Destino, nuevo: Boolean, onGuardar: (Destino) -> Unit, onBorrar: () -> Unit, onCerrar: () -> Unit) {
    var x by remember { mutableStateOf(d) }
    var buscar by remember { mutableStateOf(nuevo) }
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { Button(enabled = x.nombre.isNotBlank(), onClick = { onGuardar(x) }) { Text("Guardar") } },
        dismissButton = {
            Row {
                if (!nuevo) TextButton(onClick = onBorrar) { Text("Borrar") }
                TextButton(onClick = onCerrar) { Text("Cancelar") }
            }
        },
        title = { Text(if (nuevo) "Nuevo destino" else x.nombre) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(x.nombre.ifBlank { "Sin sitio" }, fontSize = 15.sp)
                        Ayuda("%.4f, %.4f".format(Locale.US, x.lat, x.lon))
                    }
                    OutlinedButton(onClick = { buscar = true }) { Text("Buscar sitio") }
                }
                OutlinedTextField(x.nombre, { x = x.copy(nombre = it) }, label = { Text("Nombre (Facultad, Trabajo…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Días", fontSize = 14.sp)
                Row {
                    DIAS_ORDEN.forEach { dia ->
                        FilterChip(
                            selected = dia in x.dias,
                            onClick = { x = x.copy(dias = if (dia in x.dias) x.dias - dia else x.dias + dia) },
                            label = { Text((NOMBRE_DIA[dia] ?: "").take(1)) },
                            modifier = Modifier.padding(end = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Llegas a las", modifier = Modifier.weight(1f)); BotonHora(x.desdeMin) { x = x.copy(desdeMin = it) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sales a las", modifier = Modifier.weight(1f)); BotonHora(x.hastaMin) { x = x.copy(hastaMin = it) }
                }
                Text("Cómo vas", fontSize = 14.sp)
                Column {
                    Modo.entries.chunked(3).forEach { fila ->
                        Row {
                            fila.forEach { m ->
                                FilterChip(selected = x.modo == m, onClick = { x = x.copy(modo = m) }, label = { Text("${m.emoji} ${m.etiqueta}") }, modifier = Modifier.padding(end = 4.dp))
                            }
                        }
                    }
                }
                if (x.modo == Modo.COCHE || x.modo == Modo.MOTO) {
                    OutlinedTextField(x.carreteras, { x = x.copy(carreteras = it) }, label = { Text("Carreteras (M-30, A-4)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Ayuda("Para las incidencias de la DGT en tu trayecto.")
                }
                if (x.modo == Modo.TRANSPORTE) {
                    OutlinedTextField(x.lineas, { x = x.copy(lineas = it) }, label = { Text("Líneas (C-4, L10, 441)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Ayuda("Cercanías C-x (con retrasos en directo), Metro L-x, Metro Ligero MLx o autobús.")
                }
                Paso("Margen al calcular la salida", x.margenMin, 0..60, 5, " min") { x = x.copy(margenMin = it) }
            }
        }
    )
    if (buscar) BuscarLugar("Destino", onElegido = { l -> x = x.copy(nombre = x.nombre.ifBlank { l.nombre.substringBefore(",") }, lat = l.lat, lon = l.lon); buscar = false },
        onCerrar = { buscar = false })
}

@Composable
fun BuscarLugar(titulo: String, onElegido: (Lugar) -> Unit, onCerrar: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf<List<Lugar>>(emptyList()) }
    var cargando by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf("") }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } },
        title = { Text(titulo) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, label = { Text("Calle, plaza, barrio o ciudad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre corto (opcional): Facultad, Trabajo…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(enabled = q.length >= 3 && !cargando, onClick = {
                    cargando = true
                    ambito.launch { res = withContext(Dispatchers.IO) { Lugares.buscar(q) }; cargando = false }
                }) { Text(if (cargando) "Buscando…" else "Buscar") }
                res.forEach { l ->
                    Text(l.nombre, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().clickable {
                        onElegido(if (nombre.isNotBlank()) l.copy(nombre = nombre.trim()) else l)
                    }.padding(vertical = 8.dp))
                    HorizontalDivider()
                }
            }
        }
    )
}

