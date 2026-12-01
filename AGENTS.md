# SafeBand — guía para agentes

## Proyecto

Android Kotlin, minSdk 26/target 36, JDK 17, Gradle wrapper 8.13, AGP 8.13.2, Kotlin 2.2.21, Compose BOM 2025.11.01, Material 3, Hilt, Room 2.8.5, DataStore y corrutinas. Un módulo `app`, paquetes por capa. La UI y los textos de producto están en español.

## Comandos

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew lintDebug
```

Ejecuta tests del módulo tras cambios de dominio/protocolo y compila la variante debug tras cambios Android/Compose. No afirmes pruebas con hardware si no hay ESP32 y teléfono conectados.

## Reglas de dominio

- El contrato BLE normativo es `docs/BLE_PROTOCOL.md`; cambiar formato exige actualizar documento, codec, vectores y firmware.
- La caída se detecta en ESP32. Android valida evidencia de impacto+orientación+inactividad y nunca convierte Motion en una caída propia.
- No persistir/mostrar BPM como medición real si `SignalQuality.isUsable` es falso o el valor no es plausible.
- No inventar batería, GPS, backend, entrega SMS, firmware ni funcionalidades de sensores.
- `SENT_TO_NETWORK` no significa entregado. Sin confirmación del sistema se registra pendiente/fallo, nunca éxito.
- Internet y BLE son estados independientes. No marcar `pendingSync` como sincronizado sin un gateway confirmado.
- Preservar cancelación de corrutinas y propiedad de scopes. Serializar operaciones GATT y cerrar conexiones.
- No datos simulados en rutas conectadas a hardware; previews estáticos sí están permitidos.

## Estilo

Clean Architecture en `presentation`, `domain`, `data`, `bluetooth`, `database`, `notifications`, `core`. Interfaces para repositorios, ViewModels para estado UI, `StateFlow` para estado actual y `SharedFlow` para eventos. Strings en recursos, MaterialTheme para tokens, acciones táctiles amplias y estados no comunicados solo por color. Cambios mínimos y pruebas para reglas nuevas.

Actualiza este archivo y la documentación si cambian toolchain, estructura, protocolo o comandos.
