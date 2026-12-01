# Plan de desarrollo e integración

## Etapas implementadas en la base

- [x] 1. Proyecto Android, catálogo de versiones, wrapper, Hilt, Compose, Room, DataStore y pruebas.
- [x] 2. Interfaz principal con estados vacíos explícitos; previews estáticos, sin telemetría ficticia en producción.
- [x] 3. Escaneo, permisos por versión, bonding, conexión y reconexión BLE.
- [x] 4. Recepción binaria del MPU-6050 como telemetría, separada del evento de caída.
- [x] 5. Recepción de frecuencia cardíaca con calidad, frescura, persistencia y umbrales.
- [x] 6. Alertas de caída, notificación, cuenta atrás, confirmación, ayuda y falsa alarma.
- [x] 7. Contactos y SMS opcionales con resultados verificables del sistema.
- [x] 8. Historial local y filtros por tipo/rango de fecha.
- [ ] 9. Integración física y calibración con ESP32 + MPU-6050 + MH-ET LIVE.
- [ ] 10. Optimización final basada en mediciones, pruebas de batería y accesibilidad en dispositivos.

## Protocolo primero

El contrato normativo es `docs/BLE_PROTOCOL.md`. Cualquier cambio debe actualizar a la vez: documento, decoder/encoder Kotlin, vectores de prueba y firmware. Una nueva versión incompatible debe usar otro `protocolVersion` y una estrategia de compatibilidad, no reinterpretar paquetes v1.

## Pruebas de integración obligatorias

### BLE y Android

- API 26/30 con permiso de ubicación y API 31+ con permisos Nearby Devices.
- Bluetooth desactivado antes y durante la conexión; denegación y revocación de permisos.
- Bonding Numeric Comparison/Passkey, rechazo, timeout, borrado de claves y nuevo emparejamiento.
- Pulsera fuera de alcance, reinicio del ESP32, batería agotada y reconexión tras 1 s/30 s/varios minutos.
- Servicio ausente, característica ausente, CCCD ausente y protocolVersion incompatible.
- App en segundo plano, proceso reiniciado, ahorro de batería y restricciones del fabricante.
- Verificar que un paquete inválido no genera medición ni alerta.

### Sensores

- Sin dedo/contacto, movimiento, mala perfusión, ruido y desconexión del MH-ET LIVE: la UI debe mostrar señal no confiable.
- Comparar BPM con un equipo de referencia durante reposo y movimiento; documentar error, no prometer precisión clínica.
- Batería desconocida (`255`) y ausencia de hardware de medición: mostrar «no disponible».
- Caídas simuladas de forma segura y actividades cotidianas: sentarse, tumbarse, dejar caer la pulsera, caminar, golpes y retirarse la pulsera.
- Registrar falsos positivos/negativos por algoritmo y versión. No calibrar con adultos mayores ni maniobras de riesgo.

### Emergencia

- Confirmación antes del vencimiento, falsa alarma y solicitud manual.
- Vencimiento sin contactos, SMS desactivado, permiso denegado, sin SIM, sin cobertura, multipart y error del operador.
- `SENT_TO_NETWORK`, timeout de confirmación y fallo deben mostrarse de forma distinta.
- Duplicados por reconexión: mismo `deviceAddress:eventId` no debe reiniciar la cuenta atrás ni reenviar SMS.
- Probar únicamente con contactos que hayan consentido recibir mensajes de prueba.

### UI y accesibilidad

- Compacta, tablet, rotación, multiwindow, tema claro/oscuro y escalado de fuente 200 %.
- TalkBack, contraste, foco, objetivos táctiles y acciones sin depender del color.
- Fechas estimadas marcadas; última sincronización separada de fecha del evento.
- Sin Internet pero con BLE, y con Internet pero sin BLE.

## Cierre de una versión distribuible

- [ ] `testDebugUnitTest`, lint, assemble y pruebas instrumentadas pasan.
- [ ] APK release firmado y minificado probado en dispositivo.
- [ ] Política de privacidad, consentimiento SMS y revisión de políticas de la tienda.
- [ ] Backend real o mensaje explícito de que no existe sincronización remota.
- [ ] Resultados de integración y límites del sensor documentados.
