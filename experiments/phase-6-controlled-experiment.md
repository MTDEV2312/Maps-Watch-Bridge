# Informe de Fase 6: Experimento controlado (Escenario A vs. Escenario B)

## 1. Diseño del experimento
- **Condiciones:** Teléfono Honor X6b detenido y en lugar seguro, conectado por ADB inalámbrico en modo de solo lectura. Redmi Watch 5 Active enlazado por Bluetooth (`<WATCH_MAC_566C_MASKED>`) con Mi Fitness (`3.60.0i`).
- **Objetivo:** Comparar de forma controlada el flujo completo (Notificación Android → `NotifySyncService` → `CallTaskDispatcher` → Bluetooth RFCOMM/ACL → Pantalla del reloj) entre una notificación convencional (Escenario A) y el inicio desde cero de una navegación en Google Maps (Escenario B).
- **Evidencia filtrada:** [`logs/phase-6-experiment-ab.txt`](../logs/phase-6-experiment-ab.txt).

## 2. Escenario A: Notificación convencional (WhatsApp)

- **Procedimiento:** Con línea base tomada a las `14:45:29.000`, se recibió un mensaje de texto y un sticker en WhatsApp (`com.whatsapp`).
- **Estructura de la notificación en Android:**
  - `id=1`, `category=msg`, `android.template=Notification$MessagingStyle`, `mSensitiveContent=false`.
  - `flags=ONLY_ALERT_ONCE` (**sin** `ONGOING_EVENT`, **sin** `FOREGROUND_SERVICE`, **sin** `LOCAL_ONLY`).
  - `contentView=null`, `bigContentView=null` (sin `RemoteViews` personalizado); `android.title` y `android.text` presentes.
  - Se observó además una actualización sobre el mismo `id=1` (`14:48:08.753` → `14:48:13.227`, `+4.47 s`).
- **Respuesta de Mi Fitness y Bluetooth:**
  - `14:48:10.220`: `E/NotifySyncService_12354_12810(12354): getNotificationActions notification actions is null`
  - `14:48:10.328`: `E/CallTaskDispatcher_12354_12810(12354): enqueue: call type = 7, id = 1`
  - `14:48:09.338`: `ACL Power mode change: sniff[0x02] ==> active[0x00]` (despertar inmediato para envío RFCOMM).
- **Resultado físico en el Redmi Watch 5 Active:**
  - La notificación **llegó y se visualizó** en la pantalla del reloj.
  - El sticker se mostró como texto descriptivo (*«se envió un sticker»*), y algunos caracteres especiales/emojis no soportados por la fuente del reloj se renderizaron como recuadros transparentes con borde. Esto confirma tanto la recepción como la limitación tipográfica del firmware para glifos no ASCII/iconos.

## 3. Escenario B: Navegación de Google Maps desde cero

- **Línea base previa (`14:51:15.000`):** `MAPS_ACTIVE_RECORDS: 0`, `numEnqueuedByApp=143`, `numPostedByApp=3`, `numUpdatedByApp=140`, `numRemovedByApp=3`.
- **Procedimiento:** Se inició manualmente una ruta nueva en Google Maps hasta ver la notificación en la barra del Honor X6b, observando el reloj y capturando telemetría a las `14:55:15`.
- **Telemetría exacta de Google Maps tras iniciar la ruta:**
  - `numEnqueuedByApp=238` (`+95`), **`numPostedByApp=4` (`+1` nueva publicación)**, **`numUpdatedByApp=233` (`+93` actualizaciones)**.
  - **Instante exacto de creación del nuevo registro (`mCreationTimeMs=1796673181744`):** **`2026-12-07 14:53:01.744 -05:00`**.
  - **Últimas actualizaciones capturadas (`mUpdateTimeMs`):** `14:55:14.606` y `14:55:15.897 -05:00`.
  - **Estructura:** `id=409913646`, `category=navigation`, `flags=ONGOING_EVENT|ONLY_ALERT_ONCE|NO_CLEAR|FOREGROUND_SERVICE|LOCAL_ONLY`, `bigContentView=RemoteViews` (`60984 bytes`), `android.title` (`length=38`), `android.text` (`length=41`), `mSensitiveContent=false`.
- **Cruce temporal con Mi Fitness (`PID 12354`) y Bluetooth ACL:**
  - En el segundo exacto de creación inicial (**`14:53:01.744`**), **no hubo ningún evento** de `NotifySyncService` ni `CallTaskDispatcher(type=7, id=1)`.
  - Los escasos eventos `CallTaskDispatcher(type=7, id=1)` observados en la ventana (`14:53:08`, `14:53:11`, `14:53:18`, `14:54:39`) correspondieron a notificaciones de otras aplicaciones.
  - Durante las actualizaciones finales (`14:55:14.606` y `14:55:15.897`), no hubo ningún registro en Mi Fitness ni transición Bluetooth `ACL sniff -> active` (la última había sido a las `14:54:39.993` → `sniff` a las `14:54:45.302`).
- **Resultado físico en el Redmi Watch 5 Active:**
  - **No apareció ninguna notificación de Google Maps**, ni al iniciar la ruta ni durante sus actualizaciones, mientras que las notificaciones de otras aplicaciones sí llegaron con normalidad en el mismo intervalo.

## 4. Comparación directa (Escenario A vs. Escenario B)

| Variable observada | Escenario A (WhatsApp) | Escenario B (Google Maps navegación) |
|---|---|---|
| Tipo de publicación | Nueva notificación convencional + actualización | Nueva notificación persistente (`numPostedByApp +1`) + 93 actualizaciones |
| Banderas (`originalFlags`) | `ONLY_ALERT_ONCE` | `ONGOING_EVENT \| ONLY_ALERT_ONCE \| FOREGROUND_SERVICE \| LOCAL_ONLY` |
| `category` | `msg` | `navigation` |
| Vista personalizada (`RemoteViews`) | `bigContentView=null` (`MessagingStyle`) | `bigContentView=RemoteViews` (`android.contains.customView=true`) |
| `extras.android.title` / `text` | Presentes | Presentes (`length=38` / `length=41`) |
| `mSensitiveContent` | `false` | `false` |
| Despacho en Mi Fitness (`CallTaskDispatcher`) | Sí (`type=7, id=1`) | **No** (ni en creación inicial `14:53:01.744` ni en actualizaciones) |
| Despertar ACL Bluetooth | Sí (`+6 ms`) | **No** para eventos de Maps |
| Visualización en Redmi Watch 5 Active | **Sí** (texto legible; emojis como recuadros) | **No** (silencio total) |

## 5. Comandos ejecutados (solo lectura)
- `adb -s <SERIAL> shell date "+%Y-%m-%d %H:%M:%S.%3N %z"` y `date +%s%3N`
- `adb -s <SERIAL> shell dumpsys notification | python scripts/parse_maps_nav_notif.py`
- `adb -s <SERIAL> shell dumpsys notification` (inspección estructural anonimizada de `com.whatsapp`)
- `adb -s <SERIAL> logcat -b main -d -v time -T <timestamp> --pid=12354`
- `adb -s <SERIAL> shell dumpsys bluetooth_manager` (filtrado por `shim::btm` y `<WATCH_MAC_566C_MASKED>`)

## 6. Conclusión preliminar hacia la Fase 7
El experimento refuta la suposición de que solo fallaban las actualizaciones posteriores de Maps: **Mi Fitness ni siquiera despacha al reloj la primera publicación (`numPostedByApp: 3 -> 4`, `14:53:01.744`)** de Google Maps, porque desde su origen nace marcada como `ONGOING_EVENT | FOREGROUND_SERVICE | LOCAL_ONLY | ONLY_ALERT_ONCE` (y `category=navigation`, con `RemoteViews`). Por tanto, el punto de fallo está **antes** del envío Bluetooth y del reloj: dentro del filtrado de `NotifySyncService` en Mi Fitness frente al formato de notificación de navegación de Google Maps.
