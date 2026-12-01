# Arquitectura de SafeBand

## Decisiones

Se usa un único módulo `app` con paquetes por capa para mantener el proyecto pequeño sin mezclar responsabilidades. `domain` no depende de Android, Room ni Hilt; las implementaciones concretas viven en `data`, `bluetooth`, `database` y `notifications`. Hilt conecta interfaces y ViewModels.

```text
ESP32 ──GATT──> AndroidBandRepository ──StateFlow──> ViewModels ──> Compose
                     │  ├─heartRateReadings──> ProcessHeartRateReading──> Room
                     │  └─fallEvents────────> FallAlertCoordinator─────> Room/SMS
                     └─ACK_FALL / SET_TIME──────────────^
```

### presentation

Pantallas stateless cuando es práctico y ViewModels como propietarios del estado. El tema tiene esquemas claro/oscuro completos, tipografía escalable y colores semánticos. La navegación de primer nivel usa barra inferior en ventanas compactas y rail en ventanas amplias. Las alertas de caída se colocan sobre la navegación para que no dependan de estar en el Dashboard.

### domain

Contiene modelos y contratos. Las reglas importantes son testeables en JVM:

- `HeartRateReadingValidator`: calidad utilizable y rango fisiológico amplio; no diagnostica.
- `HeartRateThresholdEvaluator`: tres lecturas consecutivas y rearme al volver a zona normal.
- `FallEvidencePolicy`: exige impacto + orientación + inactividad declarados por firmware; no ejecuta detección con Motion.
- `FallConfirmationPolicy`: cálculo determinista del vencimiento.
- `FallAlertCoordinator`: deduplicación, temporizadores, confirmación, falsa alarma, solicitud y resultado de envío.

### data / database

Room es la fuente histórica local. DataStore guarda únicamente perfil mínimo, configuración y pulsera vinculada. No se almacenan credenciales ni datos clínicos innecesarios. `pendingSync` representa estado local, no una promesa de subida.

El historial combina eventos y mediciones sin duplicar cada medición en una segunda tabla. Los eventos de SMS registran aceptación por la red o ausencia de confirmación, nunca recepción por el contacto salvo que exista una señal real de entrega.

### bluetooth

`AndroidBandRepository` posee la reconexión en un `CoroutineScope` de aplicación. Cada intento crea una `GattConnection`; las operaciones GATT se serializan con `Mutex` y tienen timeout. `Fall Event` usa Indicate; Heart Rate, Motion y Device Status usan Notify. Los cierres cancelan colectores y liberan GATT.

`BandMonitoringService` mantiene la recolección en primer plano, persiste pulsos y entrega caídas al coordinador. Los temporizadores pertenecen al scope de aplicación; al reiniciar el servicio se recuperan eventos pendientes de Room. Android puede matar el proceso: ninguna aplicación puede prometer disponibilidad absoluta y el firmware debe conservar su autonomía de detección.

### Concurrencia

- Scope de aplicación: reconexión BLE y temporizadores de caída.
- Scope del servicio: recolección y persistencia; se cancela en `onDestroy`.
- `viewModelScope`: acciones de UI y escaneo.
- `StateFlow` para el último estado visible; `SharedFlow` para lecturas/eventos que no deben convertirse en un único valor conflado.
- La cancelación se vuelve a lanzar y no se transforma en éxito o error de red.

## Flujo de emergencia

1. El ESP32 genera un evento con evidencia y lo envía por Indicate.
2. Se valida el paquete, se deduplica por `deviceAddress:eventId`, se guarda y se notifica.
3. La persona puede confirmar, cancelar una falsa alarma o pedir ayuda.
4. Si vence el plazo, se intenta SMS solo si la opción está activa y hay contactos.
5. Cada contacto produce un estado. `SENT_TO_NETWORK` no significa `DELIVERED`.
6. La confirmación local y el ACK GATT se registran por separado para no fingir recepción en la pulsera.

## Internet y funcionamiento sin conexión

BLE y Room no dependen de Internet. `ConnectivityRepositoryImpl` observa `NET_CAPABILITY_INTERNET` + `VALIDATED`, mientras `BandRepository.connection` representa exclusivamente BLE. La UI no mezcla ambos estados.

No se proporciona una implementación remota ficticia. Antes de habilitar sincronización se debe definir un gateway real, autenticación, consentimiento, cifrado, reintentos idempotentes y resolución de conflictos. Los datos permanecen pendientes si no existe ese backend.

## Seguridad y límites

- Bonding explícito antes de GATT; el firmware debe exigir LE Secure Connections y protección MITM.
- Longitudes exactas, enteros sin desbordamiento, timestamps plausibles y campos reservados.
- No se detectan caídas por un pico aislado ni se diagnostica frecuencia anormal.
- SMS es opcional y puede estar restringido por políticas de distribución; una app de Play Store debe revisar la política vigente de permisos SMS.
- Falta validación metrológica y de campo: no se afirma certificación médica ni tasa de detección.
