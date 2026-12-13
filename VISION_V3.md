# Panel de casa (v3): de la tablet olvidada al centro de la casa

## La idea en una frase

**Convierte la tablet vieja que tienes en un cajón en la pantalla de tu casa.** Por la mañana te dice
qué ponerte y a qué hora salir. Durante el día es el tablón de la familia (notas, compra,
temporizadores) y un marco de fotos. Por la noche es tu despertador con sonidos para dormir. Todo se
controla desde el móvil, sin tocar la tablet.

## Por qué se puede vender

- **Hay millones de tablets en los cajones.** En España casi todas las casas tienen una
  Galaxy Tab, iPad viejo o Lenovo que ya no se usa porque va lenta. Un Echo Show o un Nest Hub
  cuestan entre 90 y 250 €. Esto cuesta 0 € de hardware.
- **No pide cuenta, ni nube obligatoria, ni micrófono.** Funciona en la wifi de casa. La nube es
  opcional y solo guarda tus ajustes bajo un código secreto. Los asistentes de voz espían; este no.
- **Está pensado para que lo use cualquiera, también una persona mayor**: letra grande, una sola
  pantalla y nada que desplazar. Lo configura un familiar desde su móvil.
- **Útil desde el primer minuto**, sin configurar: hora, tiempo, ropa y fotos.

## A quién va dirigido

| Público | Qué le engancha |
|---|---|
| Familias con niños | Notas de la nevera, lista de la compra, temporizadores, agenda de todos |
| Personas mayores (y sus hijos) | Pantalla clara, recordatorios puestos desde el móvil del hijo, llamadas grandes, fotos de los nietos |
| Estudiantes y gente que trabaja fuera | Despertador con respaldo en el móvil, ropa, trayecto, incidencias, cuenta atrás de exámenes |
| Pisos compartidos | Lista de la compra común, notas, turnos (siguiente versión) |
| Quien invierte | Avance de mercados al despertar y resumen antes de dormir |

## Qué trae la v3 (ya hecho)

1. **Tarjetas a elegir**: el usuario decide qué 6 tarjetas ve y en qué orden (ropa, salida, agenda,
   recordatorios, notas, compra, temporizadores, mercados, aire/VPO). Ya no es "mi app", sirve para cualquiera.
2. **Notas de casa**: mensajes que se quedan en la tablet; el que la escribe ve en el móvil si se ha leído.
   Una nota nueva enciende la pantalla un momento.
3. **Lista de la compra**: se escribe en el móvil (varias cosas de golpe separadas por comas) y se
   tacha en la tablet con un toque. Desde el móvil se ve lo que ya está y se limpia.
4. **Temporizadores de cocina**: 1 a 45 minutos con un toque en la tablet, o desde el móvil. Al acabar,
   aviso a pantalla completa y pitido.
5. **Marco de fotos**: eliges fotos en el móvil y se envían por la wifi (reducidas, sin nube). Si nadie
   toca la tablet en 10 min, pasa las fotos con movimiento suave (también evita que se marque la
   pantalla), la hora, el tiempo y lo siguiente de la agenda.
6. **Sonidos para dormir**: lluvia, mar, ruido profundo y blanco, **generados en la propia tablet**
   (sin descargas ni internet), con temporizador y bajada de volumen al final.
7. Todo lo de la v2: amanecer simulado, resumen hablado, "mientras dormías", batería del móvil, efemérides, precio de la luz.

## Modelo de negocio (propuesta)

- **Gratis**: panel con hora, tiempo, ropa, agenda, notas, compra, temporizadores y 1 tablet.
- **Panel+ (pago único de 6,99 € o 1,49 €/mes)**: varias tablets y varios móviles (familia),
  marco de fotos ilimitado, sonidos para dormir, mercados, avisos de tráfico/transporte y temas.
- **Sin anuncios nunca**: es una pantalla que está siempre encendida en tu casa.
- Canal: Play Store, más vídeos cortos "resucita tu tablet vieja" (TikTok/Reels). El antes y después
  vende solo.

## Siguientes pasos para ser producto

1. **Emparejar con QR**: la tablet enseña un QR y el móvil lo escanea; así no hay que escribir IPs ni códigos.
2. **Varias personas**: cada miembro con su alarma, su ropa y su color en la agenda y las notas.
3. **Asistente de primer uso** en el móvil (como RopaTiempo): casa, a qué hora te levantas, tarjetas.
4. **Generalizar lo que es de Madrid** (Consorcio, Cercanías, VPO, festivos) como "paquetes de ciudad"
   y que la ropa y la salida funcionen en cualquier sitio (eso ya lo hacen).
5. **Widgets de domótica**: luces y enchufes (Tuya/Smart Life, Home Assistant), timbre con cámara.
6. **Turnos y tareas** de casa (pisos compartidos) y **calendario familiar** compartido.
7. Publicación: icono, nombre definitivo, política de privacidad y ficha de Play Store (las capturas son el marco de fotos y la pantalla de la mañana).

## Cómo probarla

En Android Studio: **Build Variants → app → v3Debug** e instalar en la tablet (convive con la v1 y la v2).
El móvil la encuentra solo. Las funciones nuevas están en **Hoy → 🏠 Casa** y en
**Configuración → 🧩 Tarjetas del panel**.
