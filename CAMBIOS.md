# Registro de cambios

## 2026-12-14 (22:20) · Noche v3 y clave de finanzas
- **Pantalla de noche (v3, desde las 22:00)**: hora y alarma, sonido para dormir, **qué ponerte mañana en grande**
  (tiempo de mañana con icono, prendas grandes, resumen, consejo y tramos), **el mercado** y **la vivienda con mapa**.
  Antes a esa hora salía la pantalla de noche de la v1/v2, sin VPO ni el mercado nuevo.
- **Clave de finanzas**: se guarda siempre al pulsar «Guardar y comprobar». Si sale «no correcta» porque se acaba
  de cambiar FINANZAS_KEY, empezará a funcionar sola cuando finanzas_app vuelva a analizar.
- Archivos: `app/.../ui/Grandes.kt` (TarjetaRopaManana), `ui/PanelScreen.kt` (PantallaNocheV3), móvil `ui/Ajustes.kt` (PantallaFinanzas).

## 2026-12-14 (00:15) · Seguimiento de la cartera (compras, ventas, ganado e histórico)
- Móvil → **Mi cartera** (desde Hoy → tarjeta de finanzas o Configuración → Finanzas): apuntas **compras** y
  **ventas** (fecha, acciones, importe total en €, nota). Las ventas se restan de las compras más antiguas
  primero (FIFO, como Hacienda) y al apuntarlas te dice **cuánto ganas o pierdes**.
- Pestañas: Posiciones (coste, valor, ganancia sin vender), **Ventas e histórico** (lo ganado por año, gráfico
  acumulado y cada venta), Operaciones (tocar para editar o borrar). La cartera antigua se pasa a operaciones con un botón.
- Tablet: en la tarjeta del mercado, «💰 Ganado vendiendo en 2026» → toca para ver el **histórico** a pantalla completa.
- Todo se queda en el móvil y la tablet (wifi); no sube a la nube.
- Archivos: `comun/.../datos/Cartera.kt` (nuevo: calcularCartera, VentaRealizada, posicionesDe), `comun/Config.kt`
  (Operacion), `datos/Mercados.kt`; móvil `ui/Cartera.kt` (nuevo), `ui/Ajustes.kt`, `ui/Hoy.kt`, `MainActivity.kt`;
  tablet `ui/Grandes.kt`, `ui/Detalle.kt` (VistaHistorial), `ui/PanelScreen.kt`, `PanelServicio.kt`.

## 2026-12-14 (23:30) · Mercado completo en la tablet
- **Tu cartera**: en el móvil (Configuración → Finanzas → «Tu cartera») pones acciones y lo invertido en €.
  Solo viaja por la wifi de casa: nunca se sube a la nube ni a GitHub.
- **Tarjeta del mercado**: valor total, hoy (€ y %) y total respecto a lo invertido (€ y %); tabla de acciones
  con precio, variación del día, % respecto a lo invertido y total en €; NVIDIA 5 días; **Pendiente**
  (resultados en los próximos 30 días y agenda del resumen matinal); **Titulares** (tocar para ampliar:
  por qué importa, fuente, verificación).
- **Ficha de cada acción** (tocar una fila), como finanzas_app: Resumen (análisis explicado con IA),
  Gráfico (6 meses con soportes y resistencias, indicadores, patrones y señales), Recomendación (señal, a favor,
  riesgos, fundamentales) y Noticias ampliables.
- Archivos: `app/.../ui/Grandes.kt` (TarjetaMercadoGrande, Abierto), `app/.../ui/Detalle.kt` (nuevo),
  `ui/PanelScreen.kt`, `PanelServicio.kt` (la cartera no se pisa con lo de la nube); `comun/.../datos/Mercados.kt`
  (AnalisisValor, EventoMercado, noticias completas, divisa, resumenCartera, historico), `comun/Config.kt`
  (Posicion, cartera, sinDatosPrivados); móvil `MainActivity.kt`, `ui/Ajustes.kt` (PantallaFinanzas).

## 2026-12-14 (22:30) · v3: tres tarjetas grandes
- Por defecto el panel lleva **solo 3 tarjetas, en grande** (una columna cada una), con la parte de arriba igual
  (hora, temperatura, alarma y próximas citas):
  1. **Qué ponerte** (hoy o mañana según la hora): prendas grandes, resumen, consejo, tramos, próximas horas y días.
  2. **El mercado**: titular del día de finanzas_app, índices, **NVIDIA en los últimos 5 días** (gráfico),
     tus acciones a lo largo del día (con minigráfico) y **noticias importantes** (impacto alto/medio, avisa si no están confirmadas).
  3. **Vivienda protegida con mapa**, como el widget de la app de VPO: NEW en rojo, 🔑 a la venta en verde,
     🏗 en obra en naranja, previstas en azul, tu casa en amarillo; y las noticias de las nuevas.
- Fuera de los valores por defecto: notas, aire y polen. Quitada la tarjeta «Mañana» de por la tarde.
- Quien tenía las tarjetas por defecto de antes pasa solo a las nuevas. Siguen pudiéndose elegir en el móvil.
- Archivos: `app/.../ui/Grandes.kt` y `app/.../MapaVpo.kt` (nuevos), `ui/TarjetasCasa.kt` (RejillaModulos, TarjetaModulo),
  `ui/Vistas.kt`; `comun/.../datos/Vpo.kt` (puntos del mapa, nuevas, resumen de noticias),
  `datos/Mercados.kt` (noticias, NVIDIA 5 días, acciones todo el día), `comun/Config.kt` (POR_DEFECTO); móvil `ui/Casa.kt`.

## 2026-12-14 (21:45) · v3: más app (tarde-noche, ampliar, animaciones, QR, personas, temas)
- **Tarde-noche**: desde las 19 h «Cuándo salir» pasa a ser **«Mañana»** (tiempo, ropa, hora de salida, primer evento, recordatorios).
- **Tocar una tarjeta la abre a pantalla completa**: tiempo (24 h con curva y 7 días), agenda (hoy, mañana, semana,
  exámenes), mercados (índices con gráfico, fondos con el porqué, tus acciones), vivienda (todas las cercanas y
  novedades), aire (polen con barras). Se cierra con ✕, tocando fuera o sola al minuto.
- **Animaciones**: los números del reloj se deslizan, el icono del tiempo flota y las tarjetas entran una tras otra.
- **QR para emparejar**: menú del panel → «Conectar un móvil (código QR)» (sale solo si la tablet está sin configurar);
  en el móvil, Configuración → Conexión → **Escanear QR**.
- **Personas de casa** (móvil → Configuración → Personal): nombre, icono y color; cada móvil dice «soy yo»;
  las notas salen firmadas con el color de quien las escribe y pueden ser «para» alguien.
- **Varios móviles**: al abrir la app en casa, si la tablet tiene ajustes más nuevos los coge; por la nube, los
  cambios de otro móvil llegan solos.
- **Tema y colores** (móvil → Configuración → Tarjetas del panel): automático (claro de 8 a 20 h) / claro / oscuro,
  y fondo según la hora, mar, bosque, lavanda o fuego.
- Nuevas dependencias: `com.google.zxing:core` (tablet) y `com.journeyapps:zxing-android-embedded` (móvil).
- Archivos: `app/.../ui/Vistas.kt` (nuevo), `ui/TarjetasCasa.kt`, `ui/PanelScreen.kt`, `ui/Componentes.kt` (Tema);
  `comun/.../Config.kt` (Persona, Nota.para, tema, paleta); móvil `Conexion.kt`, `MainActivity.kt`, `ui/Ajustes.kt`, `ui/Casa.kt`.

## 2026-12-14 (21:00) · Panel con más color y con aspecto de app
- **Colores**: el fondo cambia con la hora (amanecer, mañana, tarde, atardecer, noche); cada tarjeta lleva un
  degradado de su color, un icono en un cuadrado de color y el título más grande; el recuadro del tiempo es
  naranja con sol, azul con lluvia, violeta con tormenta… (también en v1 y v2).
- **Agenda en una barra fina** arriba (v3): lo de hoy, de mañana o de la semana. Si en los próximos 7 días
  hay algo importante (examen, médico, cita, viaje, vuelo, cumpleaños, entrevista…) se convierte en un aviso
  grande de colores con la cuenta atrás.
- **Tarjetas por defecto (v3)**: [ropa, salida] [mercados, vivienda] [notas, aire]. Nueva tarjeta
  **Vivienda protegida** (abiertas, en presupuesto, las más cercanas con precio) y **Aire y polen** aparte.
  Quien tenía las de antes sin cambiar pasa solo a las nuevas.
- **Tarjetas vacías bonitas** (icono grande y una frase) en lugar de texto gris.
- **Marco de fotos**: por defecto **paisajes** que la tablet descarga sola (24, y cambia 4 cada día);
  en el móvil (🏠 Casa → Marco) eliges **Paisajes / Mis fotos / Las dos**.
- Archivos: `app/.../ui/Componentes.kt` (Tarjeta, Vacio, Pastilla, colores), `ui/TarjetasCasa.kt`
  (fondoDelDia, BarraAgenda, TarjetaVivienda, TarjetaAire), `ui/PanelScreen.kt` (PantallaDia, colorCielo),
  `Casa.kt` (fotos predefinidas); `comun/.../Config.kt` (Modulo, marcoFuente), `datos/Agenda.kt`
  (semana, esImportante); `movil/.../ui/Casa.kt`.

## 2026-12-14 (20:20) · Voz del resumen
- El resumen hablado viene **apagado** (también para quien ya lo tenía: se guarda con otra clave).
- Si se activa: motor de Google si está, la voz española de más calidad sin internet, más despacio y
  más grave, por el volumen multimedia a media voz (antes iba por el de la alarma).
- `app/.../Resumen.kt` (`Voz.decir` y `Voz.hablar`), `comun/.../Config.kt` (`vozResumen`), `movil/.../ui/Ajustes.kt` (`PantallaV2`).

## 2026-12-14 (01:00) · v3 «Panel de casa» (ver VISION_V3.md)
- Nueva variante **v3** (`com.tabletcontrol.v3`, puerto 8767, nombre «Panel de casa»), además de la v1 y la v2.
- Tarjetas a elegir y ordenar desde el móvil (Configuración → 🧩 Tarjetas del panel).
- Notas de casa (con «leída» visible en el móvil), lista de la compra (se tacha en la tablet),
  temporizadores de cocina, marco de fotos (fotos enviadas por la wifi) y sonidos para dormir generados en la tablet.
- Móvil: nueva pantalla **🏠 Casa** (botón grande en Hoy).
- Firebase: registrada la app v3; `google-services.json` actualizado en `app\` y `movil\`.
- Archivos: `app/.../Casa.kt`, `app/.../ui/TarjetasCasa.kt`, cambios en `PanelScreen.kt`, `PanelServicio.kt`,
  `Servidor.kt`, `Informe.kt`, `MainActivity.kt`; `comun/.../Config.kt` (Nota, ItemCompra, Modulo),
  `Protocolo.kt`; móvil `Fotos.kt`, `ui/Casa.kt` y menús.

## 2026-12-14 (00:10) · Clave de finanzas visible y comprobada
- Móvil → Configuración → Finanzas: la clave se ve mientras escribes. «Guardar y comprobar» descarga tu
  resumen y dice si la clave es correcta (si no lo es, no se guarda).
- `comun/.../datos/Mercados.kt`: nueva `comprobarClaveFinanzas()` (antes de `cargarMercados`).
- `movil/.../ui/Ajustes.kt`: `PantallaFinanzas` reescrita.

## 2026-12-13 (23:45) · Móvil nuevo, con el estilo de RopaTiempo y finanzas_app
- **Pantalla «Hoy» en el móvil** con lo mismo que la tablet: qué ponerte (iconos de grosor de RopaTiempo),
  cuándo salir e incidencias, finanzas (avance / directo / resumen del día, fondos que se abren como en
  finanzas_app, tus acciones con gráfico), VPO, aire y polen, agenda y recordatorios.
- **Ficha completa de la tablet**: en línea o no (wifi o internet), batería, alarma (y si coincide con la
  del móvil), si tiene tus últimos ajustes, pantalla, Claude, avisos, llamadas perdidas y **qué datos le
  faltan** (con el error de cada uno). La tablet la publica en `GET /estado` y en la nube.
- **Misma lógica en los dos**: el paquete `datos` (tiempo, ropa, rutas, DGT, Consorcio, Cercanías,
  mercados y finanzas_app, VPO, aire, agenda) pasa de `app` a `comun`; el móvil lo usa tal cual.
- Ajustes con menú de tarjetas, botones − / + y reloj como RopaTiempo; accesos grandes de colores como la app de VPO.
- Archivos: `movil/.../ui/Tema.kt`, `Estilo.kt`, `Hoy.kt`, `Ajustes.kt`, `movil/.../DatosMovil.kt`,
  `Destinos.kt`, `MainActivity.kt` (nueva); `app/.../Informe.kt`; `comun/.../datos/*`.

## 2026-12-13 · Firebase configurado y marcador de Claude automático
- Firebase (proyecto `panel-tablet-7848b`): Realtime Database en Bélgica, reglas
  `/paneles/{código ≥32}` solo con sesión, acceso anónimo activado, 3 apps Android
  registradas. Probado: escribir con código largo → OK; con código corto → denegado.
- `google-services.json` puesto en `app/` y `movil/` (no se sube a GitHub).
- Nueva carpeta `marcador_claude/` (instalar.bat + instalar.ps1 + panel_hook.ps1): instala
  los hooks de Claude Code con doble clic; envía proyecto, petición y herramienta.


## 13 dic 2026 (22:50) — Usar la tablet como siempre
- Botoncito **📱** abajo a la derecha (junto al «?») y opción en el menú: abre el **escritorio habitual de Samsung**
  para usar internet u otras apps. Con el botón **Inicio** se vuelve al panel. La alarma y las llamadas siguen
  saliendo por encima de lo que estés usando.
- Si se da el permiso una vez (menú → «Permitir pantalla encendida al usar la tablet»), mientras usas la tablet
  normal la pantalla aguanta **5 minutos** sin apagarse; al volver al panel vuelve a los 30 segundos.
- Archivos: `ui/PanelScreen.kt` (AccionesPanel.usarTablet/permisoPantalla, BarraInferior, MenuPanel, guía),
  `MainActivity.kt` (usarTabletNormal, alargarTiempoPantalla, restaurarTiempoPantalla en onResume),
  `Almacen.kt` (tiempoPantallaOriginal), `AndroidManifest.xml` (WRITE_SETTINGS y queries HOME).

## 13 dic 2026 (noche) — Rediseño para que lo use cualquiera

**Pantalla de la tablet**
- Todo en **una sola pantalla horizontal**, sin desplazarse. La tablet queda bloqueada en horizontal.
- El diseño se **ajusta solo** al tamaño real de la pantalla (escala calculada sobre 1024×740), con letra más
  pequeña pero legible (14 sp el texto normal, 12 sp el secundario).
- Aspecto nuevo: fondo con degradado suave, tarjetas con borde fino y **un color por sección**
  (ropa azul, salida naranja, agenda violeta, recordatorios amarillo, finanzas verde, aire turquesa).
- Cabecera: hora grande, saludo y fecha; **el tiempo ahora** (icono, temperatura, sensación, mín/máx, amanecer
  y atardecer); próxima alarma y batería.
- Seis tarjetas fijas: Qué ponerte · Cuándo salir · Agenda · No te olvides · Finanzas · Aire, polen y vivienda.
- Barra inferior con el estado de Claude, o una pista de uso, y un botón **«?» con la guía**.
- **Guía de uso** en la propia tablet: sale la primera vez y siempre con el botón «?» o desde el menú.
- **Tocar la pantalla** la deja encendida 5 minutos más.
- Menú (mantener pulsada la hora) con textos más claros.

**Noche**
- Por defecto la pantalla está **apagada por la noche** y se enciende sola a la hora de despertarte.
- **Rato antes de dormir** (por defecto de 22:00 a 23:30, ajustable o desactivable desde el móvil): la pantalla
  se enciende tenue con una vista de noche: hora, a qué hora te despierta la alarma, el tiempo y la ropa de mañana,
  la primera cita, a qué hora salir, recordatorios de mañana y el **resumen financiero del día**.
- De noche solo encienden la pantalla la alarma y las llamadas (con brillo mínimo).

**Ropa (como RopaTiempo, con grosores)**
- Escalera de capas de RopaTiempo según la sensación térmica mínima de las horas que pasas fuera:
  ≥16° manga corta · 12-16 jersey/sudadera fina · 8-12 jersey/sudadera gorda · 4-8 jersey fino + abrigo fino ·
  0-4 jersey fino + abrigo gordo · <0 todo gordo. Los cinco umbrales se cambian en el móvil.
- Pantalón corto a partir de 24° sin lluvia; sandalias a partir de 26°; botas si la lluvia es muy probable;
  gorro por debajo de 2°; paraguas según el umbral de lluvia.
- Consejo cuando estás justo en el límite: «Si vas a estar parado o a la sombra: …».
- Dibujos de RopaTiempo: jersey fino/gordo, abrigo fino/gordo, pantalón, corto, zapatillas, botas, sandalias…

**Finanzas (ampliando finanzas_app)**
- La tarjeta cambia según la hora:
  - **Avance de la mañana** (5:00-9:00 entre semana): titular y resumen de la noche de tu backend, futuro del S&P,
    Nikkei, euro/dólar, tus acciones antes de abrir, agenda del día y avisos.
  - **Mercado en directo** (9:00-22:15): gráfico del día con relleno y línea del cierre anterior (Europa hasta
    las 15:30, S&P 500 después), estimación de tus fondos con su titular y tus valores en directo.
  - **Resumen del día** (22:15-5:00 y fines de semana): tus fondos con el porqué, quién tira y quién lastra,
    índices al cierre, tus acciones más movidas (y el post-market), resultados de mañana y qué vigilar.
- Todo sale del resumen cifrado de finanzas_app con tu clave (más Yahoo para el directo).

**Firebase (preparado)**
- Se activa **solo con poner `google-services.json`** en `app/` y en `movil/` (ver PENDIENTE_PEDRO.md).
  No hace falta el plugin de Google: el archivo se lee al compilar.
- Con Firebase: los cambios del móvil llegan a la tablet **desde cualquier sitio**; el móvil ve si la tablet está viva
  y su batería; y los botones de prueba (encender, aviso, actualizar) funcionan fuera de casa.
- La wifi se mantiene para lo urgente (llamadas y la comprobación de la alarma de respaldo), que funciona aunque
  se caiga internet.
- El móvil crea un **código secreto** que se pasa a la tablet por la wifi la primera vez.
- `google-services.json` está en `.gitignore` (el repo es público).

**App del móvil**
- **Guía rápida** arriba (se puede ocultar).
- Lo básico a la vista (Tablet, Despertador, Casa y destinos, Recordatorios) y el resto en **«Más opciones»**.
- Nuevas secciones: **Pantalla de la tablet** (minutos encendida, rato antes de dormir) y **Ropa** con los
  5 umbrales de RopaTiempo y un botón «Volver a los valores normales».
- Estado de la nube: «Tablet vista hace X min · batería Y %».

## 13 dic 2026 (tarde) — Primera versión completa
- Fases 1-5: panel, alarma con respaldo, llamadas, tiempo, ropa, salida, incidencias, agenda, finanzas, aire,
  VPO, marcador de Claude. Versión v2 con extras. App del móvil. Ver `cambios_propuestos_v2.txt`.

## 14/12 — Versión developer y por qué no se actualizaba «El mercado hoy»
- **Causa**: el análisis de finanzas_app (GitHub Actions, `backend.yml`) falló a las 07:52 con código 3 = no pudo descifrar la configuración tras cambiar FINANZAS_KEY. Además GitHub ejecuta su horario «cada 15 min» solo 1-3 veces al día, así que el resumen (noticias, análisis, eventos) llega con horas de retraso. Los precios en directo (Yahoo) sí se actualizaban cada 10 min.
- **Versión developer** (`devDebug` en tablet y móvil, «Panel dev», puerto 8768, se instala junto a las otras): lleva tus datos de `datos_personales.properties` (no está en git, no se sube a la nube):
  - `FINANZAS_KEY` se usa si en ajustes no hay clave.
  - Con `GITHUB_TOKEN`, la tablet lanza el análisis de finanzas_app cada 30 min (7-23 h; cada 2 h en fin de semana) si el último tiene más de 25 min. El móvil tiene botón «Analizar ahora».
- La tarjeta de mercado muestra la antigüedad del análisis si pasa de 1 h.
- Variantes: tablet `v1/v2/v3/devDebug`; móvil ahora `normalDebug` o `devDebug`.

## 15/12 (madrugada) — Rediseño para leer medio dormido (tablet y móvil)
**Tablet**
- Las tres tarjetas ya no miden igual: la del **mercado es la más ancha** y va en dos columnas.
- **Mercado**, en este orden: ⏰ **Pendiente** (lo más importante: hoy/mañana resaltado en amarillo), 📰 **Titulares** (nombre de la acción, qué ha pasado en ≤5 palabras y ▲ bueno / ▼ malo; toca para ampliar), 💼 **Tu cartera** con una frase («Hoy ganas 79 € (+0,6 %)»), lo que vale, lo ganado desde que compraste, **una sola gráfica del día de toda la cartera junta** y cada acción en una fila (hoy y total, sin gráficos). Debajo, los **fondos** (hoy, estimado).
- Quitado el gráfico de NVIDIA de 5 días (pediste no tener gráficos sueltos de acciones).
- Nombres cortos: «Inditex» en vez de «Industria de Diseño Textil, S.A.», fondos sin «Index Fund EUR Acc».
- **Mapa de VPO** menos alto y encuadrado **solo en la zona con viviendas a la venta, nuevas y en obra** (lo de fuera se corta). Las marcas que se pisan se juntan en una con el número (🔑13). Debajo: «Se puede pedir ya» con el precio.
- **Ningún texto se corta**: si no cabe, sigue en la línea de abajo (y los «%» y «€» no se quedan solos en una línea).
- Ropa: prendas más grandes (en dos filas si son muchas), horas y días más grandes.
- Noche: la ropa de mañana trae también **mañana por horas** y lo primero de tu agenda de mañana.
- Tema claro: amarillos, verdes y rojos más oscuros para que se lean sobre blanco.

**Móvil**
- **Barra de abajo**: Hoy · Cartera · Casa · Ajustes (se vuelve a cualquier sitio con un toque).
- Arriba, **«De un vistazo»**: ropa, a qué hora salir, lo que ganas hoy, lo más importante del mercado, VPO nuevas y la alarma. Cada fila lleva a su sitio.
- Un **aviso** arriba solo si algo va mal (tablet sin señal, clave de finanzas) con botón «Arreglar».
- Botones rápidos: Encender tablet · Destinos · Recordar.
- El mercado es igual que en la tablet; los titulares se abren al tocarlos (por qué importa y fuente). Índices plegados.
- La vivienda trae el **mismo mapa** que la tablet, y estados claros («se puede pedir», «en obra», «ayer», «12 dic»).
- El estado técnico de la tablet pasa al final.

**Para revisar el diseño sin instalar nada**: cada cambio genera **capturas** automáticas (rama `capturas` del repo; flujo «Capturas»).
