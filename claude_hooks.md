# Marcador de Claude en la tablet

La tablet tiene una ruta `POST /claude` que muestra una barra abajo del panel:
**Claude · trabajando** (morado), **NECESITA TU ACCIÓN** (naranja, y enciende la pantalla de día)
o **terminado** (verde), con la tarea, el tiempo que lleva y el número de pasos.

## Dónde funciona

- **Claude Code** (terminal, o la pestaña *Code* de la app de escritorio de Claude): sí, con "hooks".
- **El chat normal de Claude** (web, escritorio o móvil): no. El chat no permite ejecutar
  comandos en tu ordenador al usar herramientas, así que no puede avisar a la tablet.
- **El porcentaje del límite de uso**: no hay forma oficial de leerlo desde fuera de la app.

## Instalación (Claude Code)

1. En la app del móvil, sección **Marcador de Claude**, pulsa **Copiar**: copia esta
   configuración ya con la IP de tu tablet.
2. En el ordenador, abre (o crea) `C:\Users\Pedro\.claude\settings.json` y pega el bloque
   `"hooks"` (si el archivo ya tiene contenido, añade solo la parte de `"hooks"`).

```json
{
  "hooks": {
    "UserPromptSubmit": [{"hooks": [{"type": "command", "command": "curl -s -m 2 -X POST http://IP:8765/claude -d '{\"estado\":\"trabajando\",\"tarea\":\"Nueva petición\"}' >/dev/null 2>&1 || true"}]}],
    "PreToolUse": [{"hooks": [{"type": "command", "command": "curl -s -m 2 -X POST http://IP:8765/claude -d '{\"estado\":\"trabajando\"}' >/dev/null 2>&1 || true"}]}],
    "Notification": [{"hooks": [{"type": "command", "command": "curl -s -m 2 -X POST http://IP:8765/claude -d '{\"estado\":\"esperando\",\"tarea\":\"Claude necesita tu respuesta\"}' >/dev/null 2>&1 || true"}]}],
    "Stop": [{"hooks": [{"type": "command", "command": "curl -s -m 2 -X POST http://IP:8765/claude -d '{\"estado\":\"terminado\",\"tarea\":\"Ha terminado\"}' >/dev/null 2>&1 || true"}]}]
  }
}
```

(Cambia `IP` por la de tu tablet; sale en el menú del panel al mantener pulsado el reloj.
Si usas el panel v2, el puerto es `8766`.)

## Probar a mano

```
curl -X POST http://IP:8765/claude -d "{\"estado\":\"esperando\",\"tarea\":\"Prueba\",\"proyecto\":\"tabletapp\"}"
```

Campos: `estado` (trabajando · esperando · terminado · error · inactivo), `tarea`, `detalle`,
`proyecto`, `uso` (texto libre, p. ej. "40 % del límite" si algún día lo tienes), `inicio` (ms).
Si no llega nada en 30 minutos, la barra desaparece sola.

Cualquier otro programa puede usar el panel igual: `POST /aviso` con
`{"titulo","texto","icono","minutos"}` pone un aviso en pantalla.
