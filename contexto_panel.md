# Panel Tablet — contexto del proyecto

> Para retomar en un chat nuevo: lee este archivo y el repo. Actualizar al cerrar cada tanda de cambios.
> Última actualización: 13 dic 2026 (noche): rediseño a pantalla única horizontal, ropa por grosores, finanzas por momento del día,
> pantalla de noche, guía de uso y Firebase preparado. Registro detallado en CAMBIOS.md; tareas de Pedro en PENDIENTE_PEDRO.md.

## 1. Quién y cómo trabajamos
- Pedro (español; responder en español), Windows, vive en Pinar de Chamartín; entre semana va a Getafe.
- Repo: **https://github.com/javiergasca02-dev/tabletApp** (antes "tabletapp", GitHub redirige). Rama `main`.
- Carpeta local: `C:\Users\Pedro\AndroidStudioProjects\tabletControl` (NO es un clon de git: Claude escribe los
  archivos ahí directamente con las herramientas del dispositivo y además hace push al repo). Si Pedro quiere,
  puede convertirla en clon más adelante.
- Claude no puede compilar en su entorno (sin acceso a Google Maven). Verificación: cada push a `main` lanza
  `.github/workflows/build.yml`, que publica en la rama **`builds`**: `estado.txt` (sha + success/failure),
  `errores.txt`, `build.log` y los APK (`app-v1-debug.apk`, `app-v2-debug.apk`, `movil-debug.apk`).
  `tools/comprobar.sh "mensaje"` = commit + push + espera + muestra errores.
- Al dar cambios de código a mano: indicar archivo, función y línea anterior/posterior.

## 2. Idea
Tablet vieja como pantalla fija junto a la cama (no se toca). Por la mañana todo de un vistazo; por la noche el
móvil lejos. Se controla desde el móvil. Alarma en la tablet con respaldo en el móvil.

## 3. Hardware
- Samsung Galaxy Tab A 9.7" (2015) **SM-T550, Android 7.1.1 (API 25)**, 1024×768, LCD, ~1,5 GB RAM.
- Reiniciada de fábrica el 13 dic 2026. Sin "Proteger batería": Pedro comprará enchufe con temporizador.
- Bloqueo de pantalla: Ninguno. Tiempo de espera de pantalla 30 s-1 min (el panel la mantiene encendida cuando toca).

## 4. Arquitectura
- **Comunicación móvil ↔ tablet por la wifi de casa (HTTP + NSD)**, no Firebase (decisión de Claude mientras
  Pedro no estaba; explicada en cambios_propuestos_v2.txt; Firebase se podría añadir encima).
- Módulos Gradle (AGP 9.5, Kotlin integrado, Compose BOM 2026.02, compile/target 37):
  - `comun` (minSdk 25): `Config.kt` (ConfigPanel, Lugar, Destino, Modo, AlarmaDia, Recordatorio; JSON con org.json),
    `Alarmas.kt` (proximaAlarma / proximoDespertar: MISMO cálculo en tablet y móvil), `Protocolo.kt` (rutas HTTP,
    EstadoAlarma.atendidaPara, Llamada, Aviso, EstadoClaude, ResumenNoche, EstadoMovil, Http.get/post).
  - `app` = tablet (minSdk 25, desugaring java.time). Sabores **v1** (com.tabletcontrol, puerto 8765, "Panel") y
    **v2** (com.tabletcontrol.v2, puerto 8766, "Panel v2"); `BuildConfig.V2` activa los extras.
  - `movil` = móvil (minSdk 26, com.tabletcontrol.movil, "Panel móvil").

### Tablet (`app/src/main/java/com/tabletcontrol/`)
- `MainActivity.kt`: pantalla de inicio (HOME), inmersiva, atrás anulado; FLAG_KEEP_SCREEN_ON si
  despiertoHasta/alarma/llamada/amanecer; brillo: amanecer (v2) rampa, alarma 1.0, noche (23-7 h y sin alarma
  atendida en 2 h) 0.08; batería en `object Bateria`; primer arranque pide READ_CALENDAR y quitar optimización de batería.
- `PanelServicio.kt`: servicio en primer plano; recupera Almacen; Servidor; NSD (nombre = app_name); bucle de 60 s
  con Actualizador; limpia avisos/llamadas/Claude caducados. Acciones: SONAR, APAGAR, POSPONER, DESPERTAR,
  PREPARAR (actualiza todo con wakelock), AMANECER, ACTUALIZAR, REPROGRAMAR.
- `AlarmaTablet.kt`: programa SONAR (setAlarmClock), DESPERTAR, PREPARAR (−15 min), AMANECER (v2), POSPUESTA;
  sonar/apagar/posponer actualizan EstadoAlarma (instancia, atendida, atendidaInstancia). `ReceptorAlarma`,
  `ReceptorArranque`.
- `Sonido.kt` (MediaPlayer USAGE_ALARM, rampa, sube volumen de alarma al 85 % y lo restaura, autoapagado 10 min),
  `Pantalla.kt` (despertar con wakelock ACQUIRE_CAUSES_WAKEUP), `Almacen.kt` (SharedPreferences "panel"),
  `Estado.kt` (PanelEstado + `object Panel` con StateFlow), `Servidor.kt` (HTTP con ServerSocket),
  `Actualizador.kt` (ritmos por fuente; ahorro 0-4 h con pantalla apagada; DGT al final por memoria),
  `Resumen.kt` (frases del día; `Voz` TTS v2; `Amanecer` v2), `PaginaWeb.kt` (GET / con estado y ejemplos curl).
- `datos/`: `Tiempo.kt` (Open-Meteo 7 días), `Ropa.kt` (planRopa: umbrales sobre sensación mínima de las horas
  fuera, a partir de 21 h piensa en mañana; prendas con dibujos g_*.xml de RopaTiempo), `Ruta.kt` (OSRM ×1,25,
  Transitous arriveBy, estimación a pie/bici), `Trafico.kt` (DGT DATEX II; filtra por carretera del destino y a
  ≤5 km del segmento casa-destino), `Transporte.kt` (CRTM por líneas del usuario; Cercanías GTFS-RT por línea),
  `Aire.kt` (Open-Meteo air quality + polen; aviso NO2 ≥180/200/400), `Mercados.kt` (Yahoo chart 1d/15m;
  finanzas_app: descarga data/latest.enc.json, PBKDF2-SHA256 MANUAL porque API 25 no lo tiene, AES-GCM;
  muestra morning.titular, fondos estimated_change_pct con contributors), `Vpo.kt` (vpo-datos: noticias 🆕 3 días
  desde que se ven, promociones solicitables ≤ presupuesto, cercanas), `Agenda.kt` (CalendarContract.Instances 90
  días; exámenes por regex), `Festivos.kt` (Madrid 2026-2027), `ExtrasV2.kt` (efemérides Wikimedia, luz REE).
- `ui/`: `Componentes.kt`, `Tarjetas.kt` (Hoy, Salida, Agenda, Cosas, Mercados, Aire, Vpo, Luz v2, BarraClaude,
  Bienvenida), `PanelScreen.kt` (cabecera, 3 columnas en horizontal / 2 en vertical, capas Alarma/Llamada/Aviso/
  Amanecer, menú con pulsación larga en el reloj). Emojis solo hasta Unicode 9 (Android 7).
- `res/raw/raices_extra.pem` + `xml/network_security_config.xml`: raíces modernas (ISRG, FNMT, GTS, Amazon…).

### Móvil (`movil/src/main/java/com/tabletcontrol/movil/`)
- `MainActivity.kt`: toda la configuración en secciones; cada cambio se guarda y se envía a las tablets al segundo.
- `Conexion.kt` (AlmacenMovil; NSD buscar/resolver; ping; IP manual; enviarConfig; estadosAlarma),
  `Respaldo.kt` (COMPROBAR a la hora T: si la tablet no responde suena ya; RESPALDO a T+respaldo: suena si
  ninguna tablet tiene atendidaPara(T); NOCHE a T−2 min envía /noche y /movil; ReceptorBateria cada 30 min de noche),
  `ServicioAlarma.kt` (FGS mediaPlayback, notificación a pantalla completa, rampa, vibración, al apagar
  POST /alarma/apagar), `AlarmaActivity.kt`, `Llamadas.kt` (ReceptorLlamadas PHONE_STATE → /llamada
  SONANDO/EN_CURSO/COLGADA/PERDIDA; OyenteNotificaciones v2 cuenta notificaciones nocturnas por app),
  `Lugares.kt` (Nominatim + Open-Meteo geocoding), `Controles.kt`.

## 5. Decisiones tomadas con Pedro
- Panel propio (no alojar widgets). Alarma suena en la tablet; respaldo en el móvil 5 min después que se cancela si
  se apaga la de la tablet. Llamadas: suenan solo en el móvil; la tablet muestra quién llama sin sonar.
- Pantalla apagada casi siempre, se enciende por eventos; anti-marcas (desplazamiento cada 3 min).
- Modo noche con reloj tenue: APLAZADO.
- Marcador de Claude: hooks de Claude Code (claude_hooks.md). El chat normal no puede; el % de límite no es legible.
- Pidió v1 (lo hablado) y v2 (extras) para comparar + `cambios_propuestos_v2.txt`.

## 6. Estado
- Fase 1 probada por Pedro en la tablet ("funciona"). Pedro instaló la v2 en la tablet el 13 dic (primer intento eligió
  el módulo movil por error: aviso minSdk 26 > 25).
- Todo lo demás **escrito y compilando en CI, SIN PROBAR en dispositivos**.
- Pedidos de Pedro (13 dic noche) y cómo se resolvieron:
  - Pantalla única horizontal sin desplazamiento, letra más pequeña → `ui/PanelScreen.kt` (escala sobre 1024×740 con
    LocalDensity, fontScale 1), `ui/Tarjetas.kt`, `ui/Componentes.kt` (objetos C = colores y T = tamaños);
    `screenOrientation=sensorLandscape`.
  - Ropa con grosores de RopaTiempo → `datos/Ropa.kt` (`nivelCapas`, `prendasDeNivel`, umbrales 16/12/8/4/0 en ConfigPanel:
    umbralSudadera, umbralCapaGruesa, umbralAbrigo, umbralAbrigoGrueso, umbralTodoGrueso).
  - Finanzas: resumen antes de dormir, avance de la mañana, evolución intradía → `datos/Mercados.kt`
    (`momentoMercado`: AVANCE 5-9, SESION 9-22:15, CIERRE resto y finde), `TarjetaFinanzas`.
  - Pantalla apagada de noche y encendido a la hora → alarma NOCHE (`AlarmaTablet`, acción "NOCHE" en el servicio)
    enciende de `nocheDesdeMin` a `horaDormirMin` con `PantallaNoche` tenue; el resto de la noche apagada.
  - Guía sencilla y uso por una persona mayor → guía en la tablet (botón «?», primera vez), guía rápida en el móvil,
    opciones avanzadas plegadas, `GUIA_DE_USO.md`.
  - Firebase en la versión final → `comun/Nube.kt` + campos BuildConfig leídos de `google-services.json` en
    `app/` y `movil/` (función `datosFirebase` en cada build.gradle.kts). Sin el archivo, todo funciona por wifi.
    Rutas /paneles/{codigoNube}/config|estado|orden. El móvil crea `codigoNube` y lo pasa por wifi. Pendiente de que
    Pedro cree el proyecto (PENDIENTE_PEDRO.md §2).

## 7. Próximos pasos
1. Pedro prueba según `PENDIENTE_PEDRO.md` §1 y elige v1 o v2 (o mezcla). Crea Firebase (§2).
2. Corregir lo que falle (mirar http://IP:8765 → columna Estado de cada fuente).
3. Ajustar diseño en la tablet real (tamaños, qué tarjetas sobran).
4. Pendientes/ideas: modo noche, "pasé frío/calor", importar configuración de RopaTiempo, Firebase para fuera de casa,
   festivos 2028 (octubre 2027).
