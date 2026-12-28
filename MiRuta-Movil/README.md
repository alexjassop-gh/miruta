# MiRuta Móvil 0.2.0 · calibración (beta)
Complemento independiente de AutoSound, para Android 8+ y el Galaxy S24. No incluye videos, datos de Uber ni información GPS real. Sin autorización de red ni de accesibilidad. Permiso opcional de acceso de uso de apps.

## Importante: instalación paralela
La prueba 0.1 se firmó con una clave temporal de CI no recuperada. Esta beta usa el identificador mx.alexjp.mirutamovil.calibracion y el nombre visible MiRuta · Calibración. No modifica la anterior ni accede a su base privada. Exportar las jornadas antiguas antes de probar, finalizar la jornada antigua para no dejar dos GPS activos y no desinstalar la aplicación anterior. La firma de prueba no es todavía la firma permanente de producción.

## Calibración (opcional)
Activa observación; concede acceso de uso a MiRuta · Calibración. Solo durante jornada activa se registran etiquetas UBER/WAZE/OTHER y hora de cambios estables; nunca nombres de otras aplicaciones, capturas, textos de pantalla ni notificaciones. Azul ¿INICIO? indica un segundo tramo Waze tras vuelta a Uber, naranja ¿FIN? indica vuelta a Uber tras tramo Waze y viaje manual activo. Son heurísticas, no cierres/inicios automáticos, se extinguen en 90 s. Los gestos anteriores no cambian. Exportar calibración CSV desde historial genera eventos sin coordenadas, con hora local/UTC y referencia de viaje. Comparar con marcas manuales después de jornadas; puede perder cambios breves, y no mide ETA. Solo Uber/Waze, no DiDi. Los permisos son opcionales.

## Compilar
Proyecto nativo Android (Java, Gradle 8.9, Android Gradle Plugin 8.7.3, SDK 35, JDK 17). Abrir esta carpeta en Android Studio, sincronizar Gradle, instalar SDK 35 si lo pide; Build > Build APK(s). Alternativa: con Gradle 8.9 en PATH, `gradle :app:assembleDebug`. APK: `app/build/outputs/apk/debug/app-debug.apk`. Las futuras actualizaciones deben estar firmadas con la misma clave; conservar la clave de depuración local.

## Primera prueba (auto detenido)
1. Abre MiRuta Móvil. Permite ubicación **precisa** mientras se usa la app. Permite la notificación y la opción aparecer sobre otras apps.
2. Inicia jornada con la app visible. Espera señal GPS reciente. El círculo flotante debe aparecer. Arrástralo a una zona libre de la interfaz Uber/DiDi.
3. Toque corto: inicia viaje si no hay uno; si hay uno, lo cierra e inicia el siguiente inmediatamente. Pulsación larga (700 ms): cancela el viaje activo; la ruta íntegra permanece. Cierra el último viaje en la notificación o la pantalla principal.
4. Tras bloqueo de pantalla, comprueba que siguen llegando puntos; tras apagar el estéreo, vuelve a revisar el contador. En ajustes de la batería de MiRuta, puedes elegir Sin restricciones si Samsung interrumpe el servicio; no garantiza que nunca lo cierre.
5. En Historial, selecciona jornada y exporta CSV de viajes y GPX de ruta. Si olvidaste separar viajes, abre "Dividir viaje por hora" del viaje afectado. Si olvidaste iniciar y cerrar por completo un viaje, utiliza "Agregar viaje olvidado" para definir sus horas dentro de una jornada. Trabaja siempre con el auto detenido.
6. Finaliza jornada cuando termines de trabajar. Cierra el último viaje y detiene GPS. Si el teléfono mata el servicio, abre MiRuta y pulsa Reanudar jornada y GPS. Todos los puntos anteriores siguen guardados. Un reinicio, cierre forzado o pérdida de ubicación pueden dejar huecos.
7. Guarda/exporta periódicamente los archivos. Desinstalar o borrar datos destruye la base local; no hay respaldo automático en la nube.

## Límites
No identifica ni acciona botones de Uber/DiDi. Android puede ocultar superposiciones en pantallas protegidas. Distancia, tiempo inmóvil y en movimiento estimados por GPS; no clasifica semáforos de forma fiable y excluye huecos >30 s. No registra fuera de una jornada iniciada. El GPX puede visualizarse en programas compatibles; no contiene mapa interactivo interno. El CSV contiene timestamps UTC/local, estado y duración, distancia y tiempos. No accede a internet. El permiso de superposición es opcional para registro desde la app. Sin permiso de ubicación de segundo plano: iniciar/reanudar desde pantalla visible. No hay sincronización entre dispositivos ni importación de AutoSound todavía.
