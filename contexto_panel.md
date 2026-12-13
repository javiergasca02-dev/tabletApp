# Panel Tablet — contexto del proyecto

> Archivo para retomar el proyecto en un chat nuevo sin explicar desde cero.
> Actualizar cada 10-15 mensajes o al cerrar cada fase: estado, decisiones y próximos pasos.

## 1. Idea
Usar una Samsung Galaxy Tab A antigua como **pantalla fija** (no se toca) junto a la cama.
Por la mañana muestra de un vistazo todo lo importante del día; el móvil se queda lejos
por la noche sin perder información. Todo se controla **desde el móvil**.

Dos apps en el mismo repo:
- **Panel (tablet):** pantalla fija, arranca sola, se enciende por eventos.
- **Compañera (móvil):** ajustes del panel, alarma de respaldo y aviso de llamadas.
- Comunicación entre ambas: **Firebase** (plan gratuito Spark). Todo debe ser gratis.

## 2. Hardware
- Tablet: **Samsung Galaxy Tab A 9.7" (2015), SM-T550, Android 7.1.1 (API 25)**. Pantalla 1024x768,
  procesador modesto y ~1,5 GB RAM → panel ligero (pocas animaciones, refrescos espaciados).
- Reiniciada de fábrica el 13 dic 2026 (había olvidado la contraseña).
- Implicaciones técnicas: minSdk 25 en el módulo de la tablet; en API 25 se puede arrancar
  actividad al encender (BOOT_COMPLETED) y encender pantalla con flags de ventana
  (FLAG_TURN_SCREEN_ON / FLAG_SHOW_WHEN_LOCKED; setShowWhenLocked es API 27+);
  el panel se registrará como launcher (pantalla de inicio). Bloqueo de pantalla: Ninguno.
- Pantalla LCD → sin riesgo de quemado; la luz de fondo se desgasta poco a brillo bajo.
- No tiene "Proteger batería" → el usuario comprará un **enchufe con temporizador**
  (cargar unas 2-3 h al día). El panel mostrará la batería y avisará al móvil si baja del 20 %.
- Revisar que la batería no esté abombada antes de dejarla siempre enchufada.

## 3. Decisiones tomadas
- Opción elegida: **panel propio** que lee los mismos datos que las otras apps
  (no aloja los widgets existentes).
- **Alarma:** suena en la tablet. La app del móvil programa sola una alarma de respaldo
  **5 min después**. Si se apaga la de la tablet → la del móvil se cancela sola
  (vía Firebase). Si la tablet falla o no hay wifi → la del móvil suena igualmente.
- **Llamadas:** suenan solo en el móvil. Aunque el móvil esté en "No molestar", la tablet
  se enciende y muestra quién llama (sin sonido). Se detecta con el estado del teléfono
  + contactos en la app compañera → Firebase → tablet.
- **Pantalla:** apagada casi siempre; se enciende con eventos (alarma, llamada, aviso
  importante). Los elementos se mueven ligeramente (anti-marcas).
- **Modo noche / reloj tenue:** APLAZADO para más adelante.
- **Marcador de Claude:** fase posterior. Tareas, acción requerida, hilo y tiempo
  trabajando probablemente posibles (hay que investigar qué permite la app de escritorio).
  **El % del límite de uso NO se puede leer de forma oficial** → no contar con ello.

## 4. Contenido del panel
- Tiempo y ropa recomendada, incidencias de la ruta y **"sal a las HH:MM"**
  (reutiliza la lógica de RopaTiempo, repo javiergasca02-dev/ropa_app).
- Agenda del día (Google Calendar) con cuenta atrás a exámenes.
- Contaminación / protocolos de tráfico de Madrid, calidad del aire y polen.
- Resumen de mercados de la noche (EE. UU., Asia, futuros) — encaja con finanzas_app.
- VPO: solo aviso destacado cuando hay novedad o se abre un plazo (datos de
  javiergasca02-dev/vpo-datos).
- Cosas pequeñas: amanecer, cumpleaños, recordatorios añadidos desde el móvil.
- Estado de la batería de la tablet.

## 5. Fases
1. **Base de la tablet:** arranque automático, pantalla fija sin tocar, modo día,
   encendido por eventos, anti-marcas. ← ESCRITA, PENDIENTE DE PROBAR
2. **Firebase + app compañera:** ajustes desde el móvil, alarma en tablet con respaldo
   en móvil, aviso de llamadas.
3. **Tiempo, ropa, incidencias y "sal a las…".**
4. **Calendario, contaminación/polen, mercados, avisos VPO, cosas pequeñas.**
5. **Marcador de Claude.**
6. (Aplazado) Modo noche con reloj tenue.

## 6. Forma de trabajar
- Igual que en los otros proyectos: Claude escribe el código en la carpeta/repo y hace push;
  el usuario hace pull en Android Studio y prueba en la tablet/móvil.
- Al dar cambios de código: indicar archivo, función y línea anterior/posterior.
- Usuario en Windows.

## 7. Estado actual
- Repo GitHub: **javiergasca02-dev/tabletapp** (rama main). Carpeta local del proyecto:
  C:\Users\Pedro\AndroidStudioProjects\tabletControl (proyecto Android Studio, paquete com.tabletcontrol,
  minSdk 25, Compose, AGP 9.5). Claude escribe los archivos directamente en la carpeta y además hace push.
- 13 dic 2026: tablet identificada (SM-T550, Android 7.1.1) y reiniciada de fábrica.
- **Fase 1 escrita (pendiente de probar en la tablet):**
  - `MainActivity.kt`: pantalla completa sin barras, es pantalla de inicio (HOME), "atrás" no hace nada,
    se muestra sobre el bloqueo. Cada 15 s decide si mantiene la pantalla encendida
    (FLAG_KEEP_SCREEN_ON mientras ahora < despiertoHasta) y lee la batería.
  - `ui/PanelScreen.kt`: reloj grande, fecha, batería (aviso si < 20 % sin cargar), próximo despertar,
    "encendida hasta…", 6 tarjetas de marcador (Tiempo y ropa, Salida y tráfico, Agenda, Mercados,
    Aire y polen, Avisos). Anti-marcas: desplaza todo ±8 dp cada 3 min. Pulsación larga en el reloj →
    menú de pruebas (probar encendido en 1 min, mantener 10 min, apagar ya, elegir pantalla de inicio,
    abrir ajustes de Android).
  - `PanelPrefs.kt`: hora de despertar por día (por defecto L-V 6:00, S-D 11:00), minutos despierto (60),
    despiertoHasta, siguienteProgramado.
  - `Despertador.kt`: setAlarmClock para el despertar diario y de prueba; despertarPantalla() con wake lock
    ACQUIRE_CAUSES_WAKEUP 15 s + abre MainActivity y fija despiertoHasta.
  - `DespertarReceiver.kt` (alarma) y `ArranqueReceiver.kt` (BOOT_COMPLETED, actualización, cambio de hora).
  - Tema oscuro con fondo negro (themes.xml).
- Cómo se apaga la pantalla: al quitar FLAG_KEEP_SCREEN_ON se apaga según el "Tiempo de espera de pantalla"
  de Android → el usuario debe ponerlo en 30 s o 1 min.

## Próximo paso
- Usuario: probar fase 1 en la tablet (ver checklist en el chat). Luego fase 2: Firebase + módulo del móvil.

## 8. Pendiente del usuario
- [x] Modelo y versión: SM-T550, Android 7.1.1.
- [x] Carpeta de trabajo dada.
- [x] Repo GitHub (tabletapp) y proyecto Android Studio creados.
- [ ] Tablet: bloqueo "Ninguno", tiempo de espera de pantalla 30 s-1 min, actualizar Servicios de Google Play, activar depuración USB.
- [ ] Comprar enchufe con temporizador.
- [ ] Crear proyecto en Firebase con su cuenta de Google (fase 2; le guiaré).
