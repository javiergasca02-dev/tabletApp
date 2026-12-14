# Lo que tienes que hacer tú (Pedro)

## 0. NUEVO (noche del 14 al 15 dic): instalar la versión rediseñada
1. Android Studio → **File → Sync Project with Gradle Files**.
2. Borra (o deja, ya está vacío) `app\src\main\java\com\tabletcontrol\MapaVpo.kt`: el mapa ahora vive en `comun`
   para que el móvil también lo enseñe. Lo he dejado vacío para que compile igual.
3. Instala: tablet → `app` **devDebug** (o v3Debug) · móvil → `movil` **devDebug** (o normalDebug).
4. Versión developer: abre `datos_personales.properties` y pega tu **GITHUB_TOKEN** (instrucciones dentro).
   Sin token funciona igual, pero el análisis de finanzas solo se actualiza cuando GitHub quiere (1-3 veces al día).
5. (Opcional, 2 min) **Titulares de 5 palabras hechos por la IA** en finanzas_app: aplica el parche
   `finanzas_app_titular_corto.patch` (está en esta carpeta) a tu repo finanzas_app:
   `cd finanzas_app` → `git apply ..\tabletControl\finanzas_app_titular_corto.patch` → commit y push.
   Mientras no lo apliques, el panel recorta él mismo el titular (funciona, pero a veces queda raro).
6. Mira las capturas de cómo queda: rama **capturas** de GitHub (tabletApp → Code → rama capturas) o en `CAMBIOS.md`.

## 1. Poner en marcha y probar (lo primero)

### En el ordenador
1. Android Studio → **File → Open** → `C:\Users\Pedro\AndroidStudioProjects\tabletControl`.
2. Si sale «Gradle files have changed» → **Sync Now**. Espera a que termine.
3. **View → Tool Windows → Build Variants** → en el módulo **app** elige `v1Debug` o `v2Debug`
   (la v2 tiene los extras: amanecer, voz, luz, «mientras dormías»…).

### Tablet
4. Conecta la tablet por USB. Arriba, desplegable de configuración → **app**; dispositivo → la tablet → **Run ▶**.
   (Si sale el aviso «minSdk(API 26) > deviceSdk(API 25)», tienes elegido «movil»: cancela y elige «app».)
5. En la tablet acepta: permiso de **calendario** y «**ignorar optimización de batería**».
6. Botón **Inicio** → elige **Panel** (o **Panel v2**) → **Siempre**.
7. **Ajustes → Pantalla → Tiempo de espera de pantalla → 30 segundos** (el panel la mantiene encendida cuando toca).
8. Ajustes → Pantalla de bloqueo → **Ninguno**.
9. Saldrá la guía de uso: léela y pulsa «Entendido».
10. (Recomendado) Mantén pulsada la hora → **«Permitir pantalla encendida al usar la tablet»** → activa
    «Permitir modificar ajustes del sistema» → vuelve con el botón Inicio. Así, al usar la tablet normal con el
    botón 📱, la pantalla no se apaga a los 30 segundos.

### Móvil
10. Conecta el móvil → desplegable de configuración → **movil** → tu móvil → **Run ▶**.
11. Abre **Panel móvil**: arriba debe poner «Conectado». Si no, escribe la dirección que sale abajo en la tablet.
12. Configura: **Despertador** (hora de cada día + interruptor para que suene), **Casa y destinos**, tu nombre
    (en Más opciones → Personal) y, si quieres, la **clave de finanzas** (Más opciones → Finanzas).
13. Más opciones → Llamadas → **Dar permisos**; Permisos del móvil → **Notificaciones** (y «Pantalla completa» si sale).

### Probar
- Móvil → Más opciones → Probar → **Encender panel**, **Llamada**, **Aviso**.
- Tablet → mantener pulsada la hora → **Probar la alarma** (suena en 1 min). Apágala con el botón verde.
- Respaldo: pon una alarma real para dentro de 3 min desde el móvil y **no** la apagues en la tablet:
  a los 5 min suena el móvil.
- Noche: en el móvil, Más opciones → Pantalla → pon «Resumen antes de dormir» **desde** dentro de 2 min:
  la tablet se encenderá tenue con la vista de noche.
- Desde el navegador del ordenador: `http://IP-DE-LA-TABLET:8765` (o `:8766` la v2) → qué datos han cargado.

## 2. Firebase (para la versión final)

✅ **Hecho por Claude (13 dic):** proyecto `panel-tablet-7848b`, base de datos en Bélgica con reglas,
acceso anónimo, 3 apps registradas y `google-services.json` ya copiado en `app\` y `movil\`.
Solo te queda:

7. En Android Studio: **Sync** y vuelve a instalar la tablet y el móvil (Run ▶ en cada uno).
8. Abre Panel móvil **en la wifi de casa** una vez (así la tablet recibe el código secreto).
   En la sección Tablet debe salir «☁️ Tablet vista hace …».

No se sube a GitHub (está en `.gitignore`); los APK de la rama `builds` se compilan sin Firebase.

## 3. Tras la actualización del 13 dic (noche)
- En Android Studio: **File → Sync Project with Gradle Files** y vuelve a instalar **los dos** (app en la tablet, movil en el móvil).
- En `app\src\main\java\com\tabletcontrol\datos\` quedan 12 archivos vacíos (ahora viven en `comun`): puedes borrar esa carpeta.
- En el móvil, la primera vez pedirá el permiso del calendario desde la tarjeta Agenda.

## 4. Probar la v3 («Panel de casa»)
- Android Studio → **Build Variants** → `app` → **v3Debug** → Run ▶ en la tablet (convive con v1 y v2).
- Reinstala también el móvil (`movil`). En el móvil: **Hoy → 🏠 Casa** (notas, compra, temporizador, sonido, fotos)
  y **Configuración → 🧩 Tarjetas del panel**.
- Lee `VISION_V3.md`: la idea de producto y lo que haría después.

## 5. Otras cosas
- Comprar el **enchufe con temporizador** para la tablet (2-3 h de carga al día, o más si ves que no llega).
- **Marcador de Claude**: doble clic en `marcador_claude\instalar.bat` y escribe la IP de la tablet (más en `claude_hooks.md`).
- Puedes borrar 4 archivos viejos que dejé vacíos en `app\src\main\java\com\tabletcontrol`:
  `ArranqueReceiver.kt`, `Despertador.kt`, `DespertarReceiver.kt`, `PanelPrefs.kt`.
- Cuéntame qué falla o qué no te gusta (mejor con foto de la tablet).
