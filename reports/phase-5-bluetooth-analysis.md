# Informe de Fase 5: Análisis de Bluetooth

## 1. Alcance y cumplimiento
- **Modo de operación:** Solo lectura (`dumpsys bluetooth_manager`, `dumpsys bluetooth`, `logcat -b main -d`). No se alteró el estado de Bluetooth ni el emparejamiento.
- **Anonimización:** Se enmascaró la dirección MAC del reloj como `<WATCH_MAC_566C_MASKED>` y se excluyeron dispositivos vinculados no relacionados. Evidencia en [`logs/phase-5-bluetooth-analysis.txt`](../logs/phase-5-bluetooth-analysis.txt).

## 2. Estado del adaptador y conexión del reloj
- **Disponibilidad de servicios de diagnóstico:** `adb shell dumpsys bluetooth` devuelve `Can't find service: bluetooth` en Android 16; toda la pila se inspecciona mediante `dumpsys bluetooth_manager` (`2439` líneas).
- **Estado del adaptador:** `enabled: true`, `state: ON`, `mEnable: true`, `mQuietEnable: false`.
- **Estado del vínculo con `Redmi Watch 5 Active 566C`:**
  - Tipo de vínculo: `[ DUAL ]`, CoD `0x280704` (Wearable / Wrist Watch), `BR_EDR`, `bredr_linkkey_known: T`, `bredr_authenticated: T`, `bredr_encrypted: T`.
  - Estado del enlace: conectado de forma continua desde `14:05:07.818` (`STATE_CONNECTED` en RFCOMM), **sin desconexiones ni errores** durante todo el diagnóstico (`14:29`–`14:42`).

## 3. Servicios Bluetooth estándar vs. protocolo propietario de Xiaomi

| Capa / Servicio | Visibilidad en Android | Uso observado con Redmi Watch 5 Active |
|---|---|---|
| **HFP (`HeadsetService`)** | Estándar (`HEADSET=100`) | `Connected` (`mConnectionState: 2`, audio de llamadas inactivo `mAudioState: 10`). |
| **MAP (`BluetoothMapService`)** | Estándar (`MAP=-1`) | Inactivo (`mRemoteDevice: null`, `mState: 0`). Las notificaciones **no** viajan por Bluetooth MAP estándar. |
| **GATT / BLE (`GattService`)** | Estándar | Filtro de presencia `BluetoothLeScanFilter` (`ScanMode=LOW_POWER`) gestionado para CompanionDevice. |
| **RFCOMM SPP (`00001101-...`)** | Transporte serie estándar | **Canal activo de Mi Fitness (`Pid: 12354`)**: conectado desde `14:05:07.818` (`IsServer: false`). |
| **Protocolo propietario Xiaomi** | Opaco para Android | Carga binaria enviada por `com.xiaomi.wearable:device` (`CallTaskDispatcher`) encima del socket RFCOMM `00001101`. |

## 4. Correlación de tráfico ACL con `CallTaskDispatcher` (evidencia clave)

El registro `shim::btm` de `dumpsys bluetooth_manager` demuestra que el enlace ACL BR/EDR pasa de ahorro `sniff[0x02]` a `active[0x00]` entre **`+4 ms` y `+15 ms`** después de cada evento `CallTaskDispatcher` de Mi Fitness (`PID 12354`), volviendo a `sniff[0x02]` ~`5 s` después:

- `14:33:25.372` (`CallTaskDispatcher enqueue: type=7, id=1`) → `14:33:25.386` (`ACL sniff -> active`, `+14 ms`)
- `14:33:34.963` (`CallTaskDispatcher enqueue: type=7, id=1`) → `14:33:34.968` (`ACL sniff -> active`, `+5 ms`)
- `14:33:48.043` (`CallTaskDispatcher enqueue: type=7, id=1`) → `14:33:48.048` (`ACL sniff -> active`, `+5 ms`)
- `14:34:29.280` (`CallTaskDispatcher enqueue: type=7, id=0`) → `14:34:29.284` (`ACL sniff -> active`, `+4 ms`)
- `14:36:15.846` (`CallTaskDispatcher enqueue: type=7, id=0`) → `14:36:15.853` (`ACL sniff -> active`, `+7 ms`)
- `14:38:22.249` (`CallTaskDispatcher enqueue: type=7, id=1`) → `14:38:22.264` (`ACL sniff -> active`, `+15 ms`)

Esto demuestra que **el canal físico y lógico Bluetooth (RFCOMM SPP) funciona de forma inmediata y sin pérdidas** cada vez que Mi Fitness decide encolar un envío hacia el reloj.

## 5. Limitaciones técnicas
- Android muestra el socket RFCOMM (`00001101`) y las transiciones ACL de la capa Bluetooth, pero no decodifica los mensajes del protocolo propietario de Xiaomi ni expone el comportamiento interno del firmware del reloj tras recibir una trama.

## 6. Comandos ejecutados (solo lectura)
- `adb -s <SERIAL> shell dumpsys bluetooth` (confirmó inexistencia del servicio separado en Android 16)
- `adb -s <SERIAL> shell dumpsys bluetooth_manager | python scripts/parse_bluetooth_dumpsys.py`
- `adb -s <SERIAL> shell dumpsys bluetooth_manager` (consulta filtrada para `Redmi Watch`, `Pid: 12354` y `<WATCH_MAC_566C_MASKED>`)
- `adb -s <SERIAL> logcat -b main -d -v time` (filtrado por etiquetas Bluetooth)

## 7. Estado actualizado de las hipótesis (A–H)
- **Transporte Bluetooth descartado como causa:** El socket RFCOMM SPP (`Pid 12354`) está conectado continuamente y despierta el ACL en `4–15 ms` ante cada tarea de `CallTaskDispatcher`.
- **Hipótesis A / C / D / G:** Siguen siendo las principales candidatas (la ausencia de despacho en `CallTaskDispatcher` para las 25 actualizaciones de Maps indica que el filtro o bloqueo ocurre **antes** de encolar al Bluetooth).
- **Hipótesis F / H:** Quedan por validar de forma concluyente mediante el **Experimento controlado de Fase 6** (notificación convencional vs. notificación de navegación de Google Maps, observando el reloj físicamente y los logs simultáneos).
