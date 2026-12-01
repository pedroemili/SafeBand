# SafeBand

Aplicación Android para monitorizar una pulsera ESP32 con MPU-6050 y sensor de pulso MH-ET LIVE. Está diseñada para adultos mayores y familiares: BLE local, historial sin conexión, avisos de caída generados por el firmware, frecuencia cardíaca con calidad de señal y contactos de emergencia.

> **Aviso:** SafeBand es un sistema de asistencia, no un dispositivo médico certificado ni un sustituto de atención profesional. Una ausencia de alerta no garantiza que no exista una emergencia.

## Estado del proyecto

La aplicación incluye la estructura Android completa y las siguientes implementaciones reales:

- UI accesible con Jetpack Compose y Material 3: panel, pulso, historial, contactos y configuración.
- Escaneo BLE, bonding, conexión GATT, descubrimiento, CCCD, recepción en tiempo real y reconexión progresiva.
- Protocolo binario SafeBand v1 versionado, documentado y probado; no usa JSON en el enlace BLE.
- Validación estricta de paquetes y calidad del pulso. Las lecturas no confiables no se guardan como mediciones reales.
- Recepción de telemetría MPU-6050 sin reinterpretarla como una caída en Android.
- Eventos de caída por indicaciones GATT, validación de evidencia, cuenta atrás, cancelación, solicitud de ayuda y notificaciones.
- Room para mediciones, eventos, caídas y contactos; DataStore para perfil, umbrales y vinculación.
- SMS directos opcionales con permiso explícito. Se distingue «aceptado por la red» de «entregado» y «no enviado».
- Servicio de monitorización en primer plano, Hilt, corrutinas y pruebas JVM del protocolo y las políticas.

### Requisitos externos que no se simulan

1. **El firmware ESP32 debe implementar SafeBand v1** y la máquina de estados de caída. El hardware no es compatible solo por tener BLE o un ESP32. Consulta [docs/BLE_PROTOCOL.md](docs/BLE_PROTOCOL.md).
2. **La batería es opcional:** solo se muestra si Device Status proporciona 0–100 %. El ESP32 necesita medición física de batería; no se infiere.
3. **La calidad del pulso debe calcularla el firmware.** El MH-ET LIVE necesita acondicionamiento, detección de contacto y filtrado. Android nunca convierte un valor crudo en un pulso confiable.
4. **No hay backend remoto configurado.** Room marca datos pendientes y ConnectivityManager distingue Internet de BLE, pero no se declara una sincronización en la nube inexistente. Para activarla hacen falta endpoint, autenticación, consentimiento, política de privacidad y esquema de datos.
5. **El envío SMS no equivale a entrega.** Depende de SIM, permiso, red móvil y operador. No se incluye ubicación porque el hardware descrito no la proporciona.
6. Queda por ejecutar la validación con ESP32, sensores, teléfonos reales, distintas versiones de Android y pruebas de campo calibradas.

## Tecnologías y compatibilidad

- Kotlin 2.2.21, Android Gradle Plugin 8.13.2, Gradle 8.13 y JDK 17.
- `minSdk 26`, `targetSdk 36`, `compileSdk 36`.
- Compose BOM 2025.11.01, Material 3, Navigation, Lifecycle.
- Coroutines/Flow, Room 2.8.5, DataStore, Hilt.
- API 31+: `BLUETOOTH_SCAN` y `BLUETOOTH_CONNECT`; API 26–30: ubicación para escaneo BLE.
- API 33+: permiso de notificaciones en tiempo de ejecución. SMS siempre requiere consentimiento independiente.

## Compilar y probar

Configura Android SDK 36 y JDK 17 en Android Studio o en `local.properties` (`sdk.dir=...`). Desde la raíz:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew lintDebug
```

El APK debug se genera en `app/build/outputs/apk/debug/`. No uses el build release sin configurar firma y revisar las reglas de distribución.

## Preparación de la pulsera

1. Implementa el servicio y las características de [docs/BLE_PROTOCOL.md](docs/BLE_PROTOCOL.md).
2. Exige LE Secure Connections, cifrado y bonding; usa asociación con protección MITM acorde al hardware.
3. Detecta caídas en el ESP32 con evidencia temporal de impacto, cambio de orientación e inactividad. La caída libre es evidencia adicional, no obligatoria.
4. Publica calidad de señal y fallos del sensor honestamente. No envíes BPM ficticios para rellenar la UI.
5. En Ajustes, concede permisos, busca y vincula la pulsera. Al conectar se solicita emparejamiento y se envía `SET_TIME`.
6. Registra contactos y activa SMS solo tras probar el flujo con números controlados.

## Arquitectura y documentación

- [Arquitectura](docs/ARQUITECTURA.md)
- [Protocolo BLE v1](docs/BLE_PROTOCOL.md)
- [Plan y criterios de integración](docs/PLAN_DESARROLLO.md)

```text
presentation/   Compose, navegación y ViewModels
 domain/        modelos, contratos, políticas y casos de uso
 data/          repositorios, DataStore, conectividad y SMS
 bluetooth/     GATT, escaneo, bonding, servicio y codec BLE
 database/      Room, entidades y DAO
 notifications/ canales y avisos Android
 core/          reloj, DI y utilidades compartidas
```

No hay datos simulados en el camino de ejecución conectado al hardware. Los estados iniciales son «sin datos», «sin señal confiable» o «desconectado», según corresponda.
