# MiRuta Móvil 0.3.0 — beta de GPS y bitácora
Aplicación independiente, Android 8+, diseñada para Galaxy S24. No requiere internet. No contiene videos ni datos privados reales.

## Instalación y continuidad
Esta compilación de prueba usa un identificador distinto: `mx.alexjp.mirutamovil.v03`. Las versiones 0.1 y 0.2 fueron firmadas con claves temporales no recuperadas. No desinstales ni borres datos de ellas. Finaliza cualquier jornada anterior y exporta CSV, GPX y calibración antes de iniciar una jornada aquí. No ejecutarlas simultáneamente. El código soporta migración SQLite 1→2 si se usa una firma compatible en una instalación original; una app separada no puede leer bases privadas ajenas. Importación de históricos y firma permanente pendientes. El APK de depuración sirve para prueba, no garantiza actualización posterior.

## Flujo cotidiano
1. Permite ubicación precisa, notificaciones y, opcionalmente, superposición y acceso de uso.
2. Inicia jornada con la app visible. Espera GPS reciente. El botón flotante: toque corto inicia o cierra/inicia siguiente; mantener 700 ms cancela únicamente el viaje; arrastrar mueve. Conserva ruta.
3. Pausa desde la app o notificación. No pausa durante viaje activo. Continúan GPS y ruta; tiempo de pausa se resta del tiempo transcurrido de trabajo, no del tiempo inmóvil GPS. Iniciar viaje también termina la pausa.
4. Lugares de descanso: guarda estando detenido y con GPS reciente/preciso. Tras 3 minutos detenido dentro de 75 m, sin viaje activo y con muestras continuas, marca pausa desde llegada. Reanuda al salir del radio con histéresis y 15 s de confirmación. Una pausa manual solo se termina manualmente o al iniciar viaje. Si reanudas manualmente dentro de zona, no vuelve a pausarse hasta salir y reingresar (mientras el servicio sigue activo). Zonas solo en SQLite local, no en exportación compacta. Sin Bluetooth ni necesidad del estéreo.
5. Comparte avance o cierre desde la pantalla, por el diálogo Compartir de Android. Si ChatGPT no aparece, usa Guardar JSON de jornada y adjunta el archivo en el proyecto. La exportación no finaliza ni interrumpe la jornada.
6. En Historial: agregar viaje olvidado o dividirlo. Guardar CSV de viajes / calibración y GPX estándar para mapa. No se cambia el recorrido.
7. Finaliza y comparte con las dos fotos del tablero (memoria 2), resumen de ganancias y comentarios. Los datos del Vento, ingresos y notas dentro de la app son opcionales; los campos en blanco siguen siendo desconocidos. La fecha operativa es la de inicio de la jornada (zona America/Mexico_City, día desde 04:00); el JSON indica si atraviesa el límite, para conciliación posterior. No asigna automáticamente los ingresos a cada lado del límite.

## Calibración (opcional)
Sin capturas ni accesibilidad. Consulta eventos de primer plano solapados (2 minutos) y registra solo etiquetas UBER/WAZE/OTHER, sugerencias y diagnósticos de disponibilidad. Un segundo tramo Waze después de volver a Uber puede sugerir un inicio; Waze→Uber tras navegación con viaje activo puede sugerir llegada. Las sugerencias no confirman inicio/fin y no accionan Uber. Pueden fallar en paradas intermedias, aperturas manuales y eventos no entregados por Android. No usa ETA ni obtiene datos privados de Uber. Las operaciones se realizan con el auto detenido.

## JSON compacto
Formato miruta-jornada, schema 1. Identificador estable por jornada, estado y fecha de extracción, fecha operativa, GPS agregado, tiempos de movimiento/detenido/sin datos, pausas personales, paradas estimadas de al menos 30 s, viajes/cancelaciones y eventos, datos manuales y cálculos cuando existen los datos necesarios. Sin nombres de terceros, coordenadas, direcciones o fotos. Los resultados financieros usan tiempo del Vento y KMD manuales, consumo L/100 km y precio; neto significa ingresos menos gasolina estimada (no impuestos ni otros costos). No suma importes faltantes como ceros. Reimportar una misma jornada en Sheets debe actualizar su ID, no duplicar filas. El GPX contiene coordenadas privadas; no subir a GitHub. JSON y GPX son exportaciones no restaurables en esta beta.

## Build
JDK 17, Android SDK 35, Gradle 8.9, AGP 8.7.3. Abrir MiRuta-Movil en Android Studio o ejecutar `gradle :app:assembleDebug :app:assembleRelease`. Pruebas Java sin Android en tests/. CI compila y verifica firma de prueba y metadatos de APK. No es una prueba funcional en teléfono.

## Límites
GPS estimado no sustituye datos del vehículo. Pausas automáticas necesitan buenas muestras de ubicación en lugares configurados; si el teléfono pierde GPS, puede quedar continuidad indeterminada hasta volver a recibirlo. Android puede restringir procesos y superposiciones: reabrir MiRuta y reanudar si el servicio se detuvo. No hay grabación fuera de jornada, OCR, lectura de notificaciones, sincronización automática con Sheets ni control de Uber. No se envían datos salvo que el usuario elija compartir un archivo. El historial local debe respaldarse mediante exportación; no borrar datos de aplicaciones anteriores.
