# Mi Parada

App Android que te avisa antes de llegar a tu parada de autobús, para que puedas ir
con el móvil sin miedo a pasarte.

## Descargar

Última versión (APK):
**https://github.com/wgrobert42/location-alert/releases/latest/download/MiParada.apk**

1. Abre el enlace en el móvil y descarga el archivo.
2. Ábrelo. Si Android lo pide, permite "Instalar apps de origen desconocido" para tu navegador.
3. Al abrir Mi Parada, acepta la ubicación y las notificaciones, y activa
   "Mostrar sobre otras aplicaciones" cuando la app te lo sugiera: así la alarma
   ocupa toda la pantalla aunque estés usando otra app.

Las versiones nuevas se instalan encima de la anterior sin perder tus favoritos ni tu historial.

## Cómo se usa

- Pulsa **+** o **Elegir mi parada**.
- Busca la dirección, **mantén pulsado** un punto del mapa o **toca una parada azul**.
- Ajusta a qué distancia quieres el aviso (400 m por defecto) y pulsa **Activar alarma**.
- Durante el viaje tu posición es un autobús que se mueve en tiempo real por el mapa.
- Ya puedes bloquear el móvil o usar otras apps. Un minuto antes notarás una vibración
  corta y, al llegar, el viaje se guarda solo como completado y la alarma ocupa toda la
  pantalla durante un minuto (se cierra sola; **Ya voy** la para antes).

## Cómo avisa

| Situación | Sonido | Vibración |
|---|---|---|
| Con auriculares | Sonido suave, solo en los auriculares (tu música baja un momento) | Sí |
| Modo vibración | No | Sí |
| Modo normal | Sonido suave por el altavoz | Sí |
| Modo silencio | No | Sí (se puede desactivar en Ajustes) |

## Detalles técnicos

- Kotlin + Jetpack Compose, minSdk 26 (Android 8).
- Mapa: MapLibre con teselas gratuitas de OpenFreeMap (datos © OpenStreetMap), sin claves ni cuentas.
- Búsqueda: Photon (OpenStreetMap) con el geocodificador de Android como respaldo.
- Ubicación: `LocationManager` del sistema (no necesita Google Play Services).
- `core/`: lógica pura en Kotlin con pruebas (`./gradlew :core:test`).
- El APK lo compila GitHub Actions (`.github/workflows/build-apk.yml`) y lo publica como Release.
