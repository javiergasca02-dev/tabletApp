# Lo que tienes que hacer tú (Pedro)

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

1. **console.firebase.google.com** → **Crear proyecto** → `panel-tablet` (Analytics se puede desactivar).
2. Añade 3 apps **Android** (icono de Android), solo el nombre del paquete, sin descargar nada todavía:
   `com.tabletcontrol`, `com.tabletcontrol.v2`, `com.tabletcontrol.movil`.
3. **Compilación → Realtime Database → Crear base de datos** → ubicación **Bélgica (europe-west1)** →
   modo bloqueado. Después, pestaña **Reglas**, pega esto y **Publicar**:
   ```json
   {
     "rules": {
       "paneles": {
         "$codigo": {
           ".read": "auth != null && $codigo.length >= 32",
           ".write": "auth != null && $codigo.length >= 32"
         }
       }
     }
   }
   ```
4. **Compilación → Authentication → Comenzar** → proveedores → activa **Anónimo** → Guardar.
5. ⚙️ **Configuración del proyecto** → en cualquiera de las apps → descarga **google-services.json**
   (descárgalo DESPUÉS de crear la base de datos, así incluye su dirección).
6. Copia ese mismo archivo en **dos** sitios:
   - `C:\Users\Pedro\AndroidStudioProjects\tabletControl\app\google-services.json`
   - `C:\Users\Pedro\AndroidStudioProjects\tabletControl\movil\google-services.json`
7. En Android Studio: **Sync** y vuelve a instalar la tablet y el móvil (Run ▶ en cada uno).
8. Abre Panel móvil **en la wifi de casa** una vez (así la tablet recibe el código secreto).
   En la sección Tablet debe salir «☁️ Tablet vista hace …».

No se sube a GitHub (está en `.gitignore`); los APK de la rama `builds` se compilan sin Firebase.

## 3. Otras cosas
- Comprar el **enchufe con temporizador** para la tablet (2-3 h de carga al día, o más si ves que no llega).
- Si quieres el **marcador de Claude**: `claude_hooks.md`.
- Puedes borrar 4 archivos viejos que dejé vacíos en `app\src\main\java\com\tabletcontrol`:
  `ArranqueReceiver.kt`, `Despertador.kt`, `DespertarReceiver.kt`, `PanelPrefs.kt`.
- Cuéntame qué falla o qué no te gusta (mejor con foto de la tablet).
