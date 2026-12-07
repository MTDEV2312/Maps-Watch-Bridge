# Informe de Fase 4: Análisis de Xiaomi Mi Fitness (`com.xiaomi.wearable`)

## 1. Alcance y cumplimiento
- **Modo de operación:** Solo lectura (`ps`, `dumpsys notification`, `dumpsys activity service`, `dumpsys dropbox`, `logcat -b main/crash -d`).
- **Privacidad y seguridad:** No se accedió a almacenamiento privado de la aplicación, bases de datos, preferencias internas, tokens ni credenciales. Registros filtrados y anonimizados en [`logs/phase-4-mifitness-analysis.txt`](../logs/phase-4-mifitness-analysis.txt).

## 2. Estado de procesos y servicios durante la navegación

Todos los procesos de Mi Fitness (`3.60.0i`, UID `u0_a303`) permanecieron vivos, sin reinicios ni bloqueos durante la sesión activa de Google Maps (`PID 15141`):

| Proceso | PID | Estado | RSS | Rol observado |
|---|---|---|---|---|
| `com.xiaomi.wearable:device` | `12354` | `S` | `118976 KB` | Aloja `NotifySyncService` (`NotificationListenerService`) y `KeepAliveService` (`FGS`) |
| `com.xiaomi.wearable` | `18406` | `S` | `170408 KB` | Proceso principal de interfaz/coordinación |
| `com.xiaomi.wearable:persistent` | `18573` | `S` | `77000 KB` | Aloja `WearCompanionDeviceService` y `WearProxyService` |

- **Servicio de acceso a notificaciones (`NotifySyncService`):** Enlazado activamente por el sistema para el usuario `0`, presente en `Live notification listeners (12)`, **no** presente en `Snoozed notification listeners` (donde solo figura Android Auto `gearhead`), con `mListenerHints=0` y `mListenersDisablingEffects=()`.
- **Estabilidad:** `logcat -b crash` y `dumpsys dropbox` registran **0 fallos** y **0 ANR** para `com.xiaomi.wearable`.

## 3. Análisis de `logcat` (errores, excepciones y sincronización)

Al inspeccionar los tres PID (`12354`, `18406`, `18573`) con el script [`scripts/analyze_mifitness_logcat.py`](../scripts/analyze_mifitness_logcat.py):
- **Verbosidad de compilación release:** Mi Fitness (`3.60.0i`) solo emite líneas de nivel `E/` hacia `logcat -b main` (12 líneas en la ventana retenida en el búfer; los procesos `18406` y `18573` no emitieron líneas).
- **Ausencia de excepciones de ejecución:** No hay `NullPointerException`, `SecurityException`, errores de enlace ni caídas de `NotifySyncService`.
- **Patrón de despacho observado en `:device` (`12354`):**
  1. `E/NotifySyncService_12354_12810(12354): getNotificationActions notification actions is null` — mensaje emitido al procesar una notificación sin acciones rápidas (es un registro informativo etiquetado como `E/` por el desarrollador, no una excepción fatal).
  2. ~`100–120 ms` después: `E/CallTaskDispatcher_12354_12810(12354): enqueue: call type = 7, id = 1` — encolado de tarea en el despachador de comunicación con el reloj (también se observaron `call type = 7, id = 0 / 15` y `call type = 18, id = 1`).

## 4. Correlación entre actualizaciones de Google Maps y Mi Fitness

1. **Ventana acumulada (~5 min, entre Fase 3 `14:33:16` y Fase 4 `14:38:47`):**
   - En `dumpsys notification`, Google Maps mantuvo `numPostedByApp=3` (sin nuevas notificaciones) y pasó de `numUpdatedByApp=59` a **`numUpdatedByApp=84` (`+25` actualizaciones sobre `id=409913646`)**.
   - En ese mismo intervalo de ~5 minutos, `NotifySyncService` en `:device` solo registró **4** pares `getNotificationActions` + `CallTaskDispatcher(type=7, id=1)` (probablemente correspondientes a notificaciones convencionales/actualizaciones puntuales de otras apps, no al flujo continuo de 25 actualizaciones de Maps).
2. **Ventana controlada de 10 segundos (`14:38:47.000` → `14:38:58.000`):**
   - Con el teléfono detenido en la misma pantalla de ruta, Maps no emitió actualizaciones (`numUpdatedByApp` permaneció en `84` y `mUpdateTimeMs=1796672186271` sin cambios) y Mi Fitness emitió `0` líneas en `logcat`.

## 5. Limitación técnica de observabilidad
La versión comercial (`3.60.0i`) no imprime logs `D/`/`I/` en `logcat` detallando las condiciones `if (...) return` dentro de `NotifySyncService.onNotificationPosted()` (por ejemplo, si descarta `FLAG_LOCAL_ONLY`, `FLAG_ONGOING_EVENT`, `FLAG_FOREGROUND_SERVICE`, `category=navigation` o actualizaciones sobre un `key` existente). Esa discriminación se comprobará directamente mediante el experimento controlado de la **Fase 6** (Escenario A vs. Escenario B y comparación con notificación convencional).

## 6. Comandos ejecutados (solo lectura)
- `adb -s <SERIAL> shell ps -A -o PID,PPID,USER,S,RSS,NAME`
- `adb -s <SERIAL> shell dumpsys notification` (estado de `NotifySyncService` y `mListenerHints`)
- `adb -s <SERIAL> shell dumpsys activity service` sobre `NotifySyncService` y `KeepAliveService`
- `adb -s <SERIAL> logcat -b crash -d -v time` y `dumpsys dropbox`
- `adb -s <SERIAL> logcat -b main -d -v time --pid=<PID>` analizado con `scripts/analyze_mifitness_logcat.py`
- Correlación `T=0s`/`T=10s` combinando `dumpsys notification | python scripts/parse_maps_nav_notif.py` y `logcat -b main -d -v time -T <timestamp>`

## 7. Estado actualizado de las hipótesis (A–H)
- **Hipótesis E (MagicOS interrumpe/congela a Mi Fitness): DESCARTADA EN LA PRÁCTICA (muy baja probabilidad).** Los 3 procesos permanecieron activos, sin hibernación ni caídas, con `NotifySyncService` enlazado y `CallTaskDispatcher` operativo durante toda la prueba.
- **Hipótesis B (Android bloquea/modifica el texto antes del listener): DESCARTADA EN LA PRÁCTICA.** `mSensitiveContent=false`, `vis=PUBLIC` y `android.title`/`android.text` presentes.
- **Hipótesis A / C / D / G (banderas `LOCAL_ONLY`/`ONGOING_EVENT`/`FOREGROUND_SERVICE`/`ONLY_ALERT_ONCE`, actualización *in-place* o filtrado en Mi Fitness): SIGUEN COMO CANDIDATAS PRINCIPALES.**
- **Hipótesis F / H:** Pendientes de validar en Fase 5 (Bluetooth) y Fase 6 (experimento controlado con el reloj).
