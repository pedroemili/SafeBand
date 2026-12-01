# Protocolo BLE SafeBand v1

## Alcance y compatibilidad

SafeBand v1 es un protocolo GATT propio, compacto y con enteros en **little endian**. Sus características son independientes: cada notificación, indicación o escritura contiene exactamente un paquete del tipo indicado, sin cabecera común ni concatenación de paquetes.

El firmware del dispositivo **debe implementar explícitamente** este servicio, estos formatos y sus propiedades GATT. Este documento no afirma que una pulsera o hardware existente ya sea compatible con SafeBand v1. Tener una interfaz BLE o UUID similares no demuestra compatibilidad.

El codec de `app/src/main/java/com/safeband/bluetooth/protocol/` es Kotlin puro, no usa Android y puede probarse en JVM.

## Servicio y características

Servicio primario SafeBand: `3a7e4087-6d21-5c2a-bb17-582237ab4d4d`.

| Elemento | UUID | Propiedad GATT obligatoria |
| --- | --- | --- |
| Heart Rate | `9574314e-a991-53ca-801f-a51fbad9cb25` | **Notify** |
| Motion | `c512f632-3fc7-55ff-83e5-861c548fae26` | **Notify** |
| Fall Event | `b17f7d80-b773-5930-b6e4-1e8f480d8ae1` | **Indicate** |
| Device Status | `78a8f826-6fb2-5b00-88e6-38c574469240` | **Notify** |
| Control Point | `2260b31d-f4bd-5e6c-b550-230f1d9dc607` | **Write With Response** |

Las notificaciones no llevan confirmación de aplicación. Las indicaciones de caída sí requieren la confirmación GATT correspondiente; no debe sustituirse Indicate por Notify. La escritura con respuesta permite distinguir un comando aceptado por GATT de un fallo de escritura, aunque no sustituye a la lógica de ACK_FALL.

Las características con Notify o Indicate deben incluir el descriptor estándar **Client Characteristic Configuration Descriptor (CCCD), UUID `0x2902`**. El cliente habilita notificaciones con el valor CCCD `0x0001` e indicaciones con `0x0002`, según Bluetooth SIG.

Opcionalmente, el firmware puede exponer además el **Battery Service estándar `0x180F`** y su **Battery Level `0x2A19`** (0–100 %). No se debe confundir esa característica estándar opcional con el campo de batería de Device Status.

## Reglas comunes de codificación

- Los campos multibyte usan little endian: primero el byte menos significativo.
- `u8` y `u16` se interpretan sin signo; `u32` se conserva en Kotlin como `Long` para representar todo su rango.
- Los `i16` usan complemento a dos.
- El decodificador exige la longitud exacta. Un paquete truncado o con bytes adicionales se rechaza devolviendo `null`; no se intenta decodificar parcialmente.
- Los campos marcados como reservados deben transmitirse a cero. El decoder v1 rechaza un valor reservado distinto de cero.
- Una calidad, versión, batería o BPM fuera de las reglas siguientes invalida el paquete. Nunca se corrige silenciosamente un valor inválido para hacerlo parecer válido.

## Heart Rate: 5 bytes

| Offset | Tamaño | Campo |
| ---: | ---: | --- |
| 0 | 2 | `sequence`, u16 |
| 2 | 2 | `bpm`, u16, rango admitido 0–300 |
| 4 | 1 | `quality`, u8 |

Calidades definidas:

| Valor | Significado | `SignalQuality` |
| ---: | --- | --- |
| 0 | Desconocida | `UNKNOWN` |
| 1 | Buena | `GOOD` |
| 2 | Aceptable | `FAIR` |
| 3 | Pobre | `POOR` |
| 4 | Sin contacto | `NO_CONTACT` |
| 5 | Error del sensor | `SENSOR_ERROR` |

Los demás valores de calidad se rechazan. `UNKNOWN`, `POOR`, `NO_CONTACT` y `SENSOR_ERROR` no se convierten en una señal buena. En particular, un paquete sin contacto o con error no debe hacer que la interfaz presente su campo `bpm` como una medición real. El consumidor debe respetar `quality.isUsable` y no presentar `bpm == 0` como pulso válido. El rango 0–300 permite representar la ausencia de pulso mediante cero, pero la validez fisiológica depende también de la calidad.

`SafeBandPacketDecoder.decodeHeartRate` crea `HeartRateReading` con el `receivedAtEpochMillis` de recepción proporcionado por el cliente.

## Motion: 14 bytes

| Offset | Tamaño | Campo |
| ---: | ---: | --- |
| 0 | 2 | `sequence`, u16 |
| 2 | 2 | `ax`, i16, mili-g |
| 4 | 2 | `ay`, i16, mili-g |
| 6 | 2 | `az`, i16, mili-g |
| 8 | 2 | `gx`, i16, centi-grados/s |
| 10 | 2 | `gy`, i16, centi-grados/s |
| 12 | 2 | `gz`, i16, centi-grados/s |

El decoder conserva los signos y crea `MotionSample` dividiendo las aceleraciones entre 1000 para obtener g y las velocidades angulares entre 100 para obtener grados/s. También asigna el `receivedAtEpochMillis` recibido como argumento. Motion es telemetría: no es un evento de caída.

## Device Status: 8 bytes

| Offset | Tamaño | Campo |
| ---: | ---: | --- |
| 0 | 1 | `protocolVersion`, u8; debe ser **1** |
| 1 | 1 | `flags`, u8 |
| 2 | 1 | `battery`, u8; 0–100 % o 255 si se desconoce |
| 3 | 1 | Reservado, debe ser 0 |
| 4 | 4 | `epochSeconds`, u32 UTC; 0 si no está sincronizado |

Bits de `flags`:

| Bit | Máscara | Significado cuando vale 1 |
| ---: | ---: | --- |
| 0 | `0x01` | `timeValid` |
| 1 | `0x02` | `charging` |
| 2 | `0x04` | `sensorFault` |
| 3 | `0x08` | `fallDetectionEnabled` |

Una batería entre 101 y 254, ambos inclusive, o una versión distinta de 1 invalida el paquete. En `DeviceStatusPacket`, batería 255 se representa como `batteryPercent = null` y epoch 0 como `epochSeconds = null`; el flag `timeValid` se conserva por separado. La actualización de `BandTelemetry` no pertenece al codec.

## Fall Event: 17 bytes

| Offset | Tamaño | Campo |
| ---: | ---: | --- |
| 0 | 4 | `eventId`, u32 |
| 4 | 4 | `epochSeconds`, u32 UTC; 0 si se desconoce |
| 8 | 2 | `peakMilliG`, u16 |
| 10 | 1 | `orientationDeltaDeg`, u8 |
| 11 | 2 | `inactivitySeconds`, u16 |
| 13 | 1 | `algorithmVersion`, u8 |
| 14 | 1 | `evidenceFlags`, u8 |
| 15 | 2 | Reservado, debe ser 0 |

Bits de evidencia:

| Bit | Máscara | Evidencia |
| ---: | ---: | --- |
| 0 | `0x01` | Caída libre (`free-fall`) |
| 1 | `0x02` | Impacto |
| 2 | `0x04` | Cambio de orientación |
| 3 | `0x08` | Inactividad posterior |

`decodeFallEvent` necesita además la dirección del dispositivo y la hora de recepción, ya que ninguna viaja en el paquete. Crea el `FallEvent` de dominio con:

- `deviceEventId` como `Long` sin perder el bit alto de u32.
- `key = "$deviceAddress:$eventId"`, para distinguir el mismo contador en dispositivos diferentes.
- `receivedAtEpochMillis` igual a la hora de recepción suministrada.
- `detectedAtEpochMillis = epochSeconds * 1000` y `timestampEstimated = false` solo si la fecha es plausible.

La fecha se considera no plausible y se sustituye por `receivedAtEpochMillis`, marcando `timestampEstimated = true`, si `epochSeconds == 0`, si está **más de 10 minutos en el futuro** o si está **más de 365 días en el pasado** respecto a la recepción. Los límites exactos sí se aceptan. Esta sustitución evita fechas absurdas sin inventar una precisión que el dispositivo no tenía.

## Control Point

`SafeBandControlPointEncoder` genera comandos sin dependencias Android. Los argumentos u32 se validan en el rango `0..4294967295`; un valor fuera de rango es un error de programación y produce `IllegalArgumentException`.

### SET_TIME: 5 bytes

| Offset | Tamaño | Campo |
| ---: | ---: | --- |
| 0 | 1 | Opcode **1** |
| 1 | 4 | `epochSeconds`, u32 UTC |

Uso: `SafeBandControlPointEncoder.encodeSetTime(epochSeconds)`.

### ACK_FALL: 6 bytes

| Offset | Tamaño | Campo |
| ---: | ---: | --- |
| 0 | 1 | Opcode **2** |
| 1 | 4 | `eventId`, u32 del evento reconocido |
| 5 | 1 | `ack`, u8 |

Uso: `SafeBandControlPointEncoder.encodeAckFall(eventId, acknowledgement)`. Los valores de `FallAcknowledgement` son: 1 = `CONFIRMED_OK`, 2 = `HELP_REQUESTED`, 3 = `FALSE_ALARM`.

## Detección de caídas: responsabilidad obligatoria del ESP32

La detección se ejecuta **en el firmware del ESP32**, junto al IMU. Android no detecta caídas a partir de Motion: solo recibe telemetría y eventos ya generados, presenta la alerta, gestiona la respuesta de la persona y puede enviar ACK_FALL.

El algoritmo del firmware debe ser una máquina de estados temporal y evaluar las cuatro evidencias, no limitarse a comparar un pico aislado con un umbral:

1. **Caída libre:** detectar una reducción sostenida del módulo de aceleración durante la ventana definida por el algoritmo y registrar el bit 0.
2. **Impacto:** buscar después un pico de aceleración significativo, registrar el bit 1 y conservar `peakMilliG`.
3. **Orientación:** comparar la orientación previa y posterior al impacto, registrar el bit 2 y codificar el cambio en `orientationDeltaDeg`.
4. **Inactividad:** medir la ausencia de movimiento durante la ventana posterior, registrar el bit 3 e informar `inactivitySeconds`.

Las ventanas y umbrales concretos deben estar calibrados y validados con el sensor y la colocación reales. La política de disparo y cualquier cambio de umbrales deben quedar identificados mediante `algorithmVersion`. El firmware debe rellenar `evidenceFlags` con las evidencias efectivamente observadas y emitir Fall Event únicamente según esa política versionada; Android no debe reinterpretar los bits ni volver a ejecutar el algoritmo.

## Seguridad y enlace

El enlace debe usar **LE Secure Connections**, cifrado y **bonding**. Para proteger comandos y eventos frente a suplantación, el emparejamiento debe usar un método de asociación con protección MITM acorde a las capacidades de entrada/salida (por ejemplo, Numeric Comparison o Passkey Entry), no limitarse a cifrar un enlace anónimo. Las claves de bonding deben conservarse de forma segura y el firmware debe exigir el nivel de seguridad configurado antes de aceptar Control Point o emitir datos sensibles.

El codec no implementa emparejamiento ni cifrado: esas garantías pertenecen al stack BLE, al firmware y a la capa Android GATT. Write With Response tampoco sustituye autenticación ni integridad del enlace.

## Sincronización horaria

Tras establecer un enlace seguro, el cliente debe enviar SET_TIME con segundos UTC desde epoch Unix y repetir la sincronización cuando sea necesario. El firmware usa esa hora para fechar eventos y publica su reloj y `timeValid` en Device Status. Un epoch 0 significa que el reloj no está sincronizado; no debe interpretarse como una caída real ocurrida el 1 de enero de 1970.

Si un evento llega sin hora o con una fecha no plausible, se aplica la regla de estimación anterior. ACK_FALL referencia siempre el `eventId` original del paquete, aunque su timestamp haya sido estimado.
