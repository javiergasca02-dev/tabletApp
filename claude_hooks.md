# Marcador de Claude en la tablet

La tablet tiene una ruta `POST /claude` que muestra una barra abajo del panel:
**Claude · trabajando** (morado), **NECESITA TU ACCIÓN** (naranja, y enciende la pantalla de día)
o **terminado** (verde), con la tarea, el tiempo que lleva y el número de pasos.

## Dónde funciona

- **Claude Code** (terminal, o la pestaña *Code* de la app de escritorio de Claude): sí, con "hooks".
- **El chat normal de Claude** (web, escritorio o móvil): no. El chat no permite ejecutar
  comandos en tu ordenador al usar herramientas, así que no puede avisar a la tablet.
- **El porcentaje del límite de uso**: no hay forma oficial de leerlo desde fuera de la app.

## Instalación (Claude Code) — automática

1. En la carpeta del proyecto, abre `marcador_claude` y haz **doble clic en `instalar.bat`**.
2. Escribe la IP de la tablet (sale en el panel: mantén pulsado el reloj → menú) y responde
   si usas el v2. Ya está: copia `panel_hook.ps1` a `C:\Users\Pedro\.claude\`, añade los
   hooks a `settings.json` (guarda una copia `settings.json.antes_del_panel`) y manda una prueba
   a la tablet.
3. Abre una sesión nueva de Claude Code.

La barra muestra el **proyecto** (carpeta donde trabaja Claude), el inicio de tu petición y la
herramienta que está usando. Si cambia la IP de la tablet, vuelve a ejecutar `instalar.bat`.

(La opción manual con `curl` desde la app del móvil, sección *Marcador de Claude*, sigue
funcionando.)

## Probar a mano

```
curl -X POST http://IP:8765/claude -d "{\"estado\":\"esperando\",\"tarea\":\"Prueba\",\"proyecto\":\"tabletapp\"}"
```

Campos: `estado` (trabajando · esperando · terminado · error · inactivo), `tarea`, `detalle`,
`proyecto`, `uso` (texto libre, p. ej. "40 % del límite" si algún día lo tienes), `inicio` (ms).
Si no llega nada en 30 minutos, la barra desaparece sola.

Cualquier otro programa puede usar el panel igual: `POST /aviso` con
`{"titulo","texto","icono","minutos"}` pone un aviso en pantalla.
