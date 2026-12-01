# Mi Parada v2 — diseño corto

Fecha: 2026-12-01 · Aprobado por el usuario ("Adelante").

## Qué pide y por qué
El usuario se distrae con el móvil en el autobús. Quiere que el aviso sea imposible de
ignorar, que la app se sienta viva y muy fluida, y no tener que tocar nada al llegar.

## Cambios
1. **Icono A** (decisión del usuario): fondo naranja; chincheta blanca con un autobús
   naranja dentro y ondas de aviso a los lados. Capa monocroma: autobús + ondas.
2. **Fin automático del viaje** (decisión del usuario): al entrar en el radio el viaje se
   guarda como completado y deja de estar activo, sin pulsar nada. La alarma suena 60 s
   y se cierra sola; "Ya voy" solo la para antes. (Antes: 120 s y el viaje seguía activo.)
3. **Autobús en el mapa** (decisión del usuario): durante el viaje el punto azul se
   sustituye por un autobús (círculo naranja, autobús blanco, halo que late) que se mueve
   en tiempo real: con la app a la vista se pide ubicación cada 1 s y el marcador se
   desliza linealmente entre lecturas; en segundo plano se mantiene el ahorro de batería.
   La cámara sigue el viaje salvo que el usuario mueva el mapa (botón "Centrar").
4. **Modo oscuro**: ya existía; la transición claro/oscuro pasa a ser animada.
5. **Alarma a pantalla completa en cualquier situación** (hallazgo + propuesta aceptada):
   - móvil bloqueado/apagado → actividad a pantalla completa (ya existía);
   - app abierta → pantalla de alarma dentro de la app;
   - usando otra app → ventana a pantalla completa sobre otras apps (permiso
     "Mostrar sobre otras aplicaciones", se pide con un aviso en Inicio y en Ajustes).
   Rediseño: degradado naranja animado, ondas expansivas, autobús que se balancea,
   textos que entran escalonados, barra de cierre automático, botón "Ya voy".
6. **Animaciones fluidas** (pedido): transiciones entre pantallas, cambio de pestaña con
   deslizamiento según dirección, barra inferior con indicador que se desliza con muelle
   e icono que rebota, botones que se encogen al pulsar, tarjetas que entran escalonadas,
   números que cuentan, barras de progreso animadas, radio del destino que crece,
   listas con animación de elementos. Animaciones en fase de dibujo/capa para no
   recomponer.
7. **Rendimiento**: R8 (minify + shrinkResources) en release; la prueba en emulador usa
   una compilación "qa" (release optimizada + depurable) para detectar fallos de R8.

## Lógica pura (en core, con pruebas)
- `finishTrip(data, status, endedAt, distanceM, id)`: cierra el viaje activo en el historial.
- `lerp(a, b, t)`: interpolación de posición para el marcador.
- Estilo del mapa: capa `user-bus` (símbolo `bus-marker`, oculta por defecto).

## Fuera de alcance
Cambios de funciones no pedidos; otros iconos; cuentas.
