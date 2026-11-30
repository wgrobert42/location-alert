# Mi Parada — diseño

Fecha: 2026-11-30 · Estado: aprobado para empezar ("comencemos con eso que tenemos ya")

## Intención

El usuario va en autobús entretenido con el móvil y se le pasa la parada. Quiere
una app Android que siga su ubicación con la pantalla apagada y le avise cuando se
acerque a un destino que eligió en el mapa. Aspecto inspirado en su captura de
referencia: blanco, naranja intenso, tarjetas negras, tipografía grotesca grande y
apretada en títulos, esquinas muy redondeadas.

Éxito: activa la alarma, guarda el móvil o sigue usándolo, y la app le avisa a
tiempo, de la forma que él espera según el modo del teléfono, sin gastar la batería.

## Objetivos

- Elegir destino: buscar dirección, mantener pulsado en el mapa o tocar una parada
  de autobús dibujada en el mapa.
- Radio de aviso ajustable 150–1000 m (400 m por defecto), visible como círculo.
- Pantalla de viaje: metros restantes, tiempo estimado, barra de progreso naranja.
- Preaviso (~1 min antes de entrar en el radio): una vibración corta + notificación.
- Alarma a pantalla completa incluso con el móvil bloqueado; se detiene con "Ya voy".
- Favoritos (Casa, Trabajo, propios) para activar con un toque.
- "Mis viajes": historial con filtros (Todos, Este mes, Completados, Cancelados) y
  estadísticas (viajes, km, paradas a tiempo).
- Ajustes: nombre para el saludo, radio por defecto, preaviso, probar sonido, tema,
  ayuda con batería y permisos.
- GPS adaptativo: poco frecuente lejos, frecuente cerca.

## Reglas del aviso (decididas por el usuario salvo donde se indica)

| Situación | Sonido | Vibración |
|---|---|---|
| Auriculares conectados (cable, Bluetooth, USB) | Sonido suave generado por la app, **solo en los auriculares**; la música se atenúa mientras suena | Sí (decisión nuestra) |
| Modo vibración sin auriculares | No | Sí |
| Modo normal sin auriculares | El mismo sonido suave por el altavoz | Sí |
| Modo silencio sin auriculares | No | Sí (decisión nuestra: sin nada se pasaría la parada) |

El sonido es sintetizado por la app (no un archivo ni el tono del sistema): campanita
de tres notas ascendentes, timbre suave tipo marimba, que se repite y sube de volumen
poco a poco. La alarma se detiene sola a los 2 minutos si nadie la para.

## No objetivos / anti-objetivos

- Sin cuentas, login, perfil, puntos ni pagos (de la captura se copia el estilo, no esas funciones).
- Sin claves de API ni servicios de pago: ni Google Maps ni Google Places.
- No debe parecer el mapa por defecto de openstreetmap.org (el usuario lo considera feo).
- Fracaso aunque "funcione": que el aviso no suene con la pantalla apagada, que suene
  por el altavoz cuando hay auriculares o que suene estando en vibración.

## Restricciones

- Android nativo, minSdk 26, targetSdk 35. Instalación por APK (sin Play Store).
- El entorno de desarrollo no puede descargar el SDK de Android (dl.google.com
  bloqueado y el usuario no amplió la red). El APK se compila en **GitHub Actions**
  del repositorio (público) y se publica como Release con enlace estable:
  `https://github.com/wgrobert42/location-alert/releases/latest/download/MiParada.apk`.
- La lógica pura (distancias, estado del viaje, política de aviso, síntesis del sonido,
  formato, búsqueda) vive en un módulo Kotlin/JVM `core` que sí se compila y prueba
  localmente.
- Firma estable para poder actualizar encima sin desinstalar: la clave de firma no
  entra en el repo (es público); GitHub Actions la crea en la primera compilación y
  la guarda en su caché privada. Riesgo: si la caché caduca (7 días sin compilar)
  se genera otra clave y habría que desinstalar una vez.

## Enfoques considerados

1. **App nativa Kotlin + Jetpack Compose + MapLibre (elegido).** Servicio en primer
   plano fiable con pantalla apagada, buena batería, control total del estilo del mapa.
2. Flutter/React Native: no aporta nada siendo solo Android y añade peso. Descartado.
3. Web/PWA: se detiene al bloquear el móvil, incumple el propósito. Descartado.

El usuario delegó el "cómo"; la elección es nuestra.

## Diseño técnico

**Mapa.** MapLibre Native Android 11.13.5 con teselas vectoriales gratuitas de
OpenFreeMap (`https://tiles.openfreemap.org/planet`, esquema OpenMapTiles, sin clave).
Estilo propio en `assets/` (claro y oscuro) con paleta tipo Google Maps pero
minimalista: tierra gris muy claro, calles blancas con borde gris, autopistas amarillo
suave, agua azul, parques verdes, edificios tenues a zoom alto, rótulos discretos,
sin comercios; solo paradas de autobús (capa `poi`, clase `bus`) y estaciones.
Posición del usuario: punto azul con halo (estilo Google). Destino: punto naranja con
círculo del radio y línea discontinua naranja desde el usuario (como la captura).

**Ubicación.** `LocationManager` de la plataforma, sin Play Services: proveedor
`fused` si existe (API 31+), si no GPS + red. Intervalo adaptativo según distancia
restante (>5 km: 30 s; 2–5 km: 15 s; 0,8–2 km: 5 s; <0,8 km: 2 s).

**Servicio.** `TripService`, servicio en primer plano tipo `location`, iniciado desde
la app en primer plano (no requiere ubicación en segundo plano). Notificación fija con
distancia/tiempo y acción "Cancelar". Estado del viaje persistido para restaurarse si
el sistema reinicia el servicio.

**Lógica del viaje (core).** Distancia haversine. Llegada cuando distancia ≤ radio
con precisión aceptable (≤ 150 m) — o si la precisión es peor, dos lecturas seguidas.
Preaviso cuando el tiempo estimado hasta el radio ≤ 60 s (velocidad > 2 m/s) o, sin
velocidad útil, distancia ≤ radio + 300 m. Progreso = 1 − restante/inicial.

**Aviso.** `AlarmController`: decide modo con `AudioManager.ringerMode` y dispositivos
de salida. Auriculares → `AudioTrack` con uso `ASSISTANCE_NAVIGATION_GUIDANCE`,
dispositivo preferido = auriculares, foco de audio transitorio con atenuación.
Altavoz → uso `ALARM`. Vibración en patrón repetido. Notificación de alta prioridad,
categoría alarma, con `fullScreenIntent` a `AlarmActivity` (sobre la pantalla de
bloqueo).

**Búsqueda.** Photon (photon.komoot.io, OSM, gratuito, sin clave) con sesgo a la
posición actual; respaldo con `android.location.Geocoder`. Nombre de un punto
pulsado: geocodificación inversa (Photon `/reverse`, respaldo Geocoder).

**Datos.** Un JSON local (kotlinx.serialization) con favoritos, historial, ajustes y
viaje activo, expuesto como `StateFlow`.

**UI.** Compose, una actividad, barra inferior: Inicio · Favoritos · (+) · Viajes ·
Ajustes, con botón central negro (+) = nuevo destino, como la captura. Fuente Inter
(texto) e Inter Display (títulos, interletrado negativo). Naranja `#FF6A00`, negro
`#0F0F0F`, tarjetas grises `#F4F4F5`, radios 24–28 dp, píldoras. Tema oscuro
siguiendo al sistema (o forzado en ajustes), con estilo de mapa oscuro.

**Permisos.** Ubicación precisa, notificaciones (13+), pantalla completa (14+, se
guía al ajuste si falta), y sugerencia de quitar optimización de batería.

## Queda a criterio del constructor

Textos exactos, iconos, animaciones, distribución fina de pantallas, umbrales menores
(p. ej. auto‑parada de alarma), estructura de paquetes y pruebas.
