# Panel de la tablet (tabletapp)

Una tablet Samsung Galaxy Tab A (SM-T550, Android 7.1.1) convertida en panel fijo junto a la cama:
alarma, tiempo y ropa, hora de salida e incidencias, agenda, mercados, aire y polen, vivienda protegida
y aviso de llamadas. Se configura con una app del móvil por la wifi de casa.

| Módulo | Qué es |
|---|---|
| `app` | Panel de la tablet. Dos variantes: **v1** (`com.tabletcontrol`, puerto 8765) y **v2** (`com.tabletcontrol.v2`, puerto 8766) |
| `movil` | "Panel móvil": configuración, alarma de respaldo, aviso de llamadas |
| `comun` | Configuración, protocolo y cálculo de alarmas compartidos |

- Contexto completo para retomar en otro chat: `contexto_panel.md`
- Diferencias entre v1 y v2 y cómo probar: `cambios_propuestos_v2.txt`
- Marcador de Claude: `claude_hooks.md`
- Compilación: cada push a `main` compila en GitHub Actions; los APK y el registro quedan en la rama `builds`
  (`tools/comprobar.sh "mensaje"` sube, espera y muestra errores).

Fuentes de datos (gratis, sin claves): Open-Meteo (tiempo, aire, polen), OSRM y Transitous (rutas),
DGT DATEX II, Consorcio de Transportes de Madrid, Renfe GTFS-RT (CC BY 4.0), Yahoo Finance,
vpo-datos, finanzas_app (cifrado), Red Eléctrica (v2), Wikipedia (v2).
