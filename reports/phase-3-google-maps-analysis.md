# Informe de Fase 3: Análisis de Google Maps en navegación activa

## 1. Alcance y cumplimiento
- **Modo de operación:** Solo lectura (`dumpsys notification`, `dumpsys activity services`, `pidof`, `logcat -b events/main -d`).
- **Privacidad:** No se capturaron ni almacenaron destinos de navegación, direcciones ni texto plano de notificaciones (solo metadatos estructurales y longitudes de cadena). Evidencia filtrada en [`logs/phase-3-maps-navigation.txt`](../logs/phase-3-maps-navigation.txt).

## 2. Identificación y metadatos de la notificación de navegación

Durante la sesión de navegación iniciada manualmente en Google Maps (`26.48.01.1027729593`, PID `15141`):

| Atributo | Valor observado |
|---|---|
| Paquete / UID | `com.google.android.apps.maps` / `10145` |
| Servicio asociado (`LiveTripsService`) | `com.google.android.apps.gmm.directions.livetrips.service.LiveTripsService` (`isForeground=true`, `types=0x00000008` [`LOCATION`]) |
| ID / Tag / Key | `id=409913646`, `tag=null`, `key=0\|com.google.android.apps.maps\|409913646\|null\|10145` |
| Categoría | `category=navigation` |
| Importancia / Prioridad | `importance=4` (`HIGH`), `pri=2`, `isNoisy=false` |
| Visibilidad | `vis=1` (`PUBLIC`) |
| Contenido sensible (`mSensitiveContent`) | `false` |
| Banderas (`flags`) | `ONGOING_EVENT \| ONLY_ALERT_ONCE \| NO_CLEAR \| FOREGROUND_SERVICE \| LOCAL_ONLY` |
| Banderas originales (`originalFlags`) | `ONGOING_EVENT \| ONLY_ALERT_ONCE \| FOREGROUND_SERVICE \| LOCAL_ONLY` (`NO_CLEAR` añadido por Android por ser FGS) |
| Grupo (`groupKey`) | `0\|com.google.android.apps.maps\|g:xwp` |

### Hallazgo crítico en banderas
Google Maps marca explícitamente su notificación de navegación con cuatro características clave que afectan al reenvío a relojes inteligentes:
1. **`FLAG_LOCAL_ONLY`:** Indica al sistema y a los gestores de acompañantes que la notificación está pensada solo para el dispositivo local (no para puentearse a dispositivos externos).
2. **`FLAG_ONGOING_EVENT` y `FLAG_FOREGROUND_SERVICE` (`NO_CLEAR`):** Notificación persistente ligada a un servicio en primer plano (`LiveTripsService`).
3. **`FLAG_ONLY_ALERT_ONCE`:** Suprime nuevas alertas sonoras/hápticas en actualizaciones posteriores (`mIsInterruptive=false`, `mSound=null`, `mVibration=null`).
4. **No es notificación promocionada Android 16:** No presenta estilo `ProgressStyle` ni bandera de notificación promocionada (`AppOp POST_PROMOTED_NOTIFICATIONS` estaba en `ignore` según Fase 2).

## 3. Estructura del contenido expuesto por Android

- **Vistas personalizadas (`RemoteViews`):**
  - `contentView=null`, `headsUpContentView=null`
  - `bigContentView=com.google.android.apps.maps/0x7f0e0113 (29040 bytes): android.widget.RemoteViews`
  - `android.contains.customView=Boolean (true)`
- **Campos estándar en `Notification.extras`:**
  - `android.title=String [length=19]`
  - `android.text=String [length=21]`
  - `android.subText=null`, `android.largeIcon=null`
- **Conclusión sobre accesibilidad de datos:** Aunque la vista expandida en el teléfono usa un `RemoteViews` personalizado (`29040 bytes`), Android **sí expone** texto legible en los campos estándar `extras.android.title` (19 caracteres) y `extras.android.text` (21 caracteres) dentro del `StatusBarNotification` accesible a un `NotificationListenerService`.

## 4. Comportamiento ante actualizaciones (T=0s vs. T=6s)

| Métrica | Fase 2 (reposo) | Fase 3 (T=0s) | Fase 3 (T=6s) |
|---|---|---|---|
| `id` / `key` | — | `409913646` | `409913646` (idéntico) |
| `mCreationTimeMs` | — | `1796671909173` | `1796671909173` (sin cambio) |
| `mUpdateTimeMs` | — | `1796671990883` | `1796671996337` (`+5454 ms`) |
| `when` | — | `1796671990863` | `1796671996322` (`+5459 ms`) |
| `numEnqueuedByApp` | `40` | `61` | `62` (`+1`) |
| `numPostedByApp` | — | `3` | `3` (sin cambio) |
| `numUpdatedByApp` | — | `58` | `59` (`+1`) |
| `numRemovedByApp` | — | `2` | `2` (sin cambio) |

**Evidencia:** Google Maps **no crea notificaciones nuevas por cada indicación o cambio de distancia**; mantiene un único `NotificationRecord` persistente (`id=409913646`) y ejecuta actualizaciones silenciosas *in-place* sobre el mismo identificador (`numPostedByApp` permanece en `3` mientras `numUpdatedByApp` sube de `58` a `59` en 6 segundos).

*Nota sobre `logcat -b events`:* Este compilado de Android 16 / MagicOS 10 no emite entradas `notification_enqueue` visibles en el búfer `events` para el shell; el seguimiento exacto de publicaciones/actualizaciones proviene de `dumpsys notification` (`AggregatedStats` y marcas temporales del `NotificationRecord`).

## 5. Pista preliminar capturada para Fase 4
En el búfer `logcat -b main` del proceso `:device` de Mi Fitness (`PID 12354`, que aloja `NotifySyncService`), se observó únicamente:
- `E/NotifySyncService_12354_12810(12354): getNotificationActions notification actions is null` (en varios momentos previos y a las `14:33:25.253`), sin registros de error al momento de iniciar la navegación (`14:31:43`). Se profundizará en la **Fase 4**.

## 6. Comandos ejecutados (solo lectura)
- `adb -s <SERIAL> shell dumpsys notification | python scripts/parse_maps_nav_notif.py` (en `T=0s` y `T=6s`)
- `adb -s <SERIAL> shell pidof com.google.android.apps.maps` y `pidof com.xiaomi.wearable`
- `adb -s <SERIAL> shell dumpsys activity services com.google.android.apps.maps`
- `adb -s <SERIAL> logcat -b events -d -v time` (filtrado por paquete/UID/ID)
- `adb -s <SERIAL> logcat -b main -d -v time` y `--pid=12354` (filtrado por `NotifySync` / paquetes objetivo)

## 7. Estado actualizado de las hipótesis (A–H)
- **Hipótesis B (Android modifica o limita la notificación antes de que Mi Fitness la reciba): PIERDE FUERZA.** `mSensitiveContent=false`, `vis=PUBLIC`, `importance=HIGH`, y `extras` contiene `android.title` y `android.text` sin censura de contenido sensible.
- **Hipótesis A / C / D / G (características de la notificación de Maps vs. reglas de filtrado/actualización de Mi Fitness): GANAN MUCHA FUERZA.** Maps emite una única notificación con `ONGOING_EVENT | FOREGROUND_SERVICE | LOCAL_ONLY | ONLY_ALERT_ONCE`, `category=navigation`, `bigContentView=RemoteViews`, y la actualiza *in-place* (`numUpdatedByApp` incrementa sin crear nuevos `id`).
- **Hipótesis E:** Baja probabilidad (confirmado que Mi Fitness `18406` y `:device` `12354` siguen activos).
- **Hipótesis F / H:** Siguen abiertas hasta auditar Mi Fitness (Fase 4), Bluetooth (Fase 5) y el experimento controlado (Fase 6).
