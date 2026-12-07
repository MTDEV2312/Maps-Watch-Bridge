# Informe de diagnóstico: Google Maps y Redmi Watch 5 Active

## 1. Resumen ejecutivo

Se investigó en modo estrictamente de solo lectura por qué las indicaciones de navegación de Google Maps se muestran en la barra de notificaciones del **HONOR X6b** (Android 16 / MagicOS 10.0.0), pero no aparecen en el **Xiaomi Redmi Watch 5 Active** conectado mediante **Xiaomi Mi Fitness (`3.60.0i`)**.

La evidencia directa obtenida por ADB (`dumpsys notification`, `dumpsys bluetooth_manager`, `dumpsys powergenius`, `appops` y `logcat`) demuestra que **el enlace Bluetooth y la protección en segundo plano de MagicOS funcionan correctamente**, y que **el punto de fallo ocurre dentro del servicio `NotifySyncService` de Xiaomi Mi Fitness antes de encolar cualquier envío hacia el reloj**.

Google Maps publica su navegación mediante una única notificación persistente de servicio en primer plano (`LiveTripsService`, `id=409913646`) marcada con las banderas `ONGOING_EVENT | ONLY_ALERT_ONCE | NO_CLEAR | FOREGROUND_SERVICE | LOCAL_ONLY`, `category=navigation` y `bigContentView=RemoteViews`. El experimento controlado demostró que Mi Fitness **descarta esa notificación desde la primera publicación (`numPostedByApp +1`) y no solo sus actualizaciones posteriores**, mientras que sí reenvía de inmediato notificaciones convencionales (WhatsApp, incluso con actualizaciones posteriores sobre el mismo `id`).

Para lograr indicaciones de navegación en el Redmi Watch 5 Active sin modificar su firmware ni obtener acceso root, los cambios de configuración por sí solos no bastan; el camino viable es validar mediante prueba controlada una **puerta de enlace/reemisión de notificaciones convencionales** (automatización o aplicación ligera) que lea `extras.android.title` y `extras.android.text` (presentes y sin marcado sensible) y publique notificaciones estándar con control de frecuencia. La visualización de un mapa gráfico en el reloj no es viable sin soporte oficial o modificación de firmware.

---

## 2. Información del entorno

| Componente | Detalle verificado |
|---|---|
| Fabricante / Marca | `HONOR` |
| Modelo / Dispositivo | `JDY-LX3P` (`HONOR X6b`, `HNJDY-M1`) |
| Sistema operativo | Android `16` (nivel de API `36`, parche de seguridad `2026-11-01`) |
| Capa de fabricante | `MagicOS_10.0.0` (`System 10.0.0(3QVG)`, `ro.build.magic_api_level=42`, `ro.build.magic_lite.enable=true`) |
| Compilación | `JDY-L43P 10.0.0.186(C605E7R2P2)` |
| Conexión ADB | Depuración inalámbrica (`<LOCAL_IP>:<PORT>`, estado `device`; `adb_wifi_enabled=1`, `adb_enabled=0`) |
| Google Maps | `com.google.android.apps.maps` — `26.48.01.1027729593` (`versionCode=1068905304`, `minSdk=32`, `targetSdk=37`, instalador `com.android.vending`) |
| Xiaomi Mi Fitness | `com.xiaomi.wearable` — `3.60.0i` (`versionCode=360000`, `minSdk=26`, `targetSdk=36`, instalador `com.android.vending`) |
| Reloj vinculado | `Redmi Watch 5 Active 566C` (`<WATCH_MAC_566C_MASKED>`, `[ DUAL ]`, CoD `0x280704`) |

---

## 3. Auditoría de permisos

Se diferenciaron tres capas de control en Android 16 / MagicOS 10:

### 3.1 Permisos estándar y en tiempo de ejecución
- **Google Maps (`com.google.android.apps.maps`, UID `10145`):** `POST_NOTIFICATIONS=granted`, `ACCESS_FINE_LOCATION=granted`, `ACCESS_COARSE_LOCATION=granted`, `FOREGROUND_SERVICE_LOCATION=granted`, `POST_NOTIFICATION=allow` en `appops`.
- **Xiaomi Mi Fitness (`com.xiaomi.wearable`, UID `10303`):** `POST_NOTIFICATIONS=granted`, `BLUETOOTH_CONNECT=granted`, `BLUETOOTH_SCAN=granted`, `ACCESS_FINE_LOCATION=granted`, `ACCESS_BACKGROUND_LOCATION=granted`, `FOREGROUND_SERVICE*` (`CONNECTED_DEVICE`, `LOCATION`, `HEALTH`, `DATA_SYNC`) y `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` todos concedidos (`granted=true`). En `appops`: `RUN_IN_BACKGROUND=allow`, `RUN_ANY_IN_BACKGROUND=allow`, `POST_NOTIFICATION=allow`, `START_FOREGROUND=allow (running)`.

### 3.2 Permisos especiales de Android
- **Acceso a notificaciones (`BIND_NOTIFICATION_LISTENER_SERVICE`):** Habilitado en `enabled_notification_listeners` y activo en tiempo real (`Live notification listeners`) para `com.xiaomi.wearable/com.xiaomi.wearable.home.devices.ble.sync.NotifySyncService` (`user 0`, `SYSTEM_ALLOW_LISTED`, no pospuesto, `mListenerHints=0`).
- **Companion Device Manager (`dumpsys companiondevice`):** Asociación activa `mId=8` para `Redmi Watch 5 Active 566C` (`mRevoked=false`, `mPending=false`, `isPrimary=true`).
- **`RECEIVE_SENSITIVE_NOTIFICATIONS` en Mi Fitness:** `ignore` en `appops`. Se verificó en Fase 3 y Fase 6 que Google Maps publica con `mSensitiveContent=false`, por lo que esta restricción **no bloquea** la navegación.
- **`POST_PROMOTED_NOTIFICATIONS` en Google Maps:** Aparece `granted=true` en `dumpsys package`, pero `ignore` (`default`) en `appops`; la notificación de Maps no utiliza estilo promocionado (`ProgressStyle`).

### 3.3 Gestión de energía y segundo plano de MagicOS
- **Ahorro global:** `power_saving_on=0`, `mDeviceIdleMode=false`, `mLightDeviceIdleMode=false` (`deep=INACTIVE`, `light=INACTIVE`).
- **Honor PowerGenius (`dumpsys powergenius ApplistMgr`):** `com.xiaomi.wearable` figura explícitamente en **`mNeverOptimizeApps`** y **`mStandbyProtectedApps`**. `mUnallowedHighPowerNotification` está vacío (`[]`).
- **Standby e hibernación:** `com.xiaomi.wearable` en bucket `10` (`ACTIVE`), `hib_wearable=false`. Aunque no figura en `dumpsys deviceidle whitelist` (Doze AOSP, `66` entradas), mantiene `KeepAliveService` en primer plano (`foregroundId=1001`, `types=0x18`) y sus tres procesos activos sin interrupción.

---

## 4. Análisis de notificaciones

Durante sesiones reales de navegación en Google Maps (`LiveTripsService`, `PID 15141`), Android registró consistentemente una única notificación activa por sesión:

| Propiedad | Valor observado |
|---|---|
| `id` / `tag` / `key` | `id=409913646`, `tag=null`, `key=0\|com.google.android.apps.maps\|409913646\|null\|10145` |
| Canal y grupo | Grupo `NAVIGATION` (`Funciones de los mapas`), `mImportance=4` (`HIGH`), `mSound=null`, `mVibrationEnabled=false` |
| Categoría / Visibilidad | `category=navigation`, `vis=1` (`PUBLIC`), `pri=2`, `mSensitiveContent=false` |
| Banderas (`flags`) | `ONGOING_EVENT \| ONLY_ALERT_ONCE \| NO_CLEAR \| FOREGROUND_SERVICE \| LOCAL_ONLY` |
| Banderas originales (`originalFlags`) | `ONGOING_EVENT \| ONLY_ALERT_ONCE \| FOREGROUND_SERVICE \| LOCAL_ONLY` |
| Vistas (`contentView` / `bigContentView`) | `contentView=null`, `headsUpContentView=null`, `bigContentView=RemoteViews` (`29040`–`60984 bytes`), `android.contains.customView=true` |
| Campos de texto en `extras` | `android.title` (`length=19` en Fase 3; `length=38` en Fase 6) y `android.text` (`length=21` en Fase 3; `length=41` en Fase 6) |

### Comportamiento de publicación y actualización
- **Creación única y actualización *in-place*:** En la Fase 3 (`T=0s` vs. `T=6s`), `mCreationTimeMs=1796671909173` permaneció constante mientras `mUpdateTimeMs` avanzó `+5454 ms` (`numPostedByApp=3` fijo; `numUpdatedByApp` pasó de `58` a `59`).
- **Alta frecuencia:** Entre la Fase 2 (reposo) y el final de la Fase 6, `numEnqueuedByApp` de Maps subió de `40` a `238`. En poco más de dos minutos de ruta nueva (Escenario B), Maps generó `1` publicación nueva (`numPostedByApp: 3 -> 4`) y `93` actualizaciones (`numUpdatedByApp: 140 -> 233`).
- **Dato clave para soluciones:** Aunque Google Maps renderiza la tarjeta expandida mediante `RemoteViews`, **Android sí expone texto dinámico en `extras.android.title` y `extras.android.text`** dentro del `NotificationRecord`.

---

## 5. Análisis de Mi Fitness

- **Procesos en ejecución continua:** `12354` (`com.xiaomi.wearable:device`, `118976 KB`, aloja `NotifySyncService` y `KeepAliveService`), `18406` (`com.xiaomi.wearable`, `170408 KB`) y `18573` (`com.xiaomi.wearable:persistent`, `77000 KB`).
- **Estabilidad:** `0` crashes y `0` ANR en `logcat -b crash` y `dumpsys dropbox`.
- **Comportamiento en `logcat` (compilación release `3.60.0i`):**
  - Solo emite registros de nivel `E/`.
  - Cada notificación convencional que Mi Fitness acepta y reenvía al reloj sigue una firma exacta en `:device` (`12354`, hilo `12810`):
    1. `E/NotifySyncService_12354_12810(12354): getNotificationActions notification actions is null` (si la notificación no tiene botones de acción).
    2. ~`100–120 ms` después: `E/CallTaskDispatcher_12354_12810(12354): enqueue: call type = 7, id = 1` (despacho al reloj).
- **Ausencia de despacho para Maps:** Durante el periodo en que Google Maps acumuló `25` actualizaciones (entre Fase 3 y Fase 4) y durante las `94` operaciones de Maps en Escenario B (`1` publicación inicial + `93` actualizaciones), `NotifySyncService` y `CallTaskDispatcher` no emitieron eventos asociados a Maps.

---

## 6. Análisis de Bluetooth

- **Interfaz de diagnóstico:** `dumpsys bluetooth` no existe en esta compilación de Android 16; la auditoría se realizó sobre `dumpsys bluetooth_manager` (`2439` líneas).
- **Estado del adaptador y vínculo:** Bluetooth encendido (`enabled: true`, `state: ON`). El `Redmi Watch 5 Active 566C` mantiene emparejamiento autenticado y cifrado (`BR_EDR`, `bredr_authenticated: T`, `bredr_encrypted: T`).
- **Distinción entre servicios Bluetooth estándar y protocolo propietario:**
  - `HeadsetService` (HFP): conectado (`mConnectionState: 2`, llamadas).
  - `BluetoothMapService` (MAP): inactivo (`mState: 0`); las notificaciones no usan el perfil MAP estándar.
  - `GattService`: filtro pasivo BLE (`LOW_POWER`) para detección de presencia.
  - **Transporte real de notificaciones (`RFCOMM SPP`):** `com.xiaomi.wearable:device` (`Pid: 12354`) mantiene sockets RFCOMM (`UUID 00001101-0000-1000-8000-00805f9b34fb`) conectados de forma continua desde `14:05:07.818` (`STATE_CONNECTED`). Sobre ese socket estándar viaja el protocolo binario propietario de Xiaomi.
- **Correlación física de transmisión (`shim::btm`):** Cero desconexiones ni errores. Cada vez que `CallTaskDispatcher` encola un evento (`type=7`), el enlace ACL con el reloj cambia de `sniff[0x02]` a `active[0x00]` en **`+4 ms` a `+15 ms`**. Cuando Mi Fitness no encola la notificación, no existe tráfico hacia el reloj.

---

## 7. Experimentos realizados

| Aspecto | Escenario A: WhatsApp (convencional) | Escenario B: Google Maps (navegación nueva) |
|---|---|---|
| **Inicio / evento** | Mensaje de texto + sticker (`id=1`), actualización a `+4.47 s` | Ruta nueva desde cero (`numPostedByApp: 3 -> 4`, `14:53:01.744 -05:00`) + `93` actualizaciones |
| **Banderas** | `ONLY_ALERT_ONCE` | `ONGOING_EVENT \| ONLY_ALERT_ONCE \| NO_CLEAR \| FOREGROUND_SERVICE \| LOCAL_ONLY` |
| **Categoría / Vista** | `category=msg`, `MessagingStyle`, `bigContentView=null` | `category=navigation`, `bigContentView=RemoteViews` (`60984 bytes`) |
| **`extras` de texto** | `android.title` y `android.text` presentes | `android.title` (`len=38`) y `android.text` (`len=41`) presentes |
| **`NotifySyncService` / `CallTaskDispatcher`** | Sí (`14:48:10.220` / `14:48:10.328`, `type=7, id=1`) | **No** (silencio total en `14:53:01.744` y en las actualizaciones `14:55:14`–`14:55:15`) |
| **Bluetooth ACL (`shim::btm`)** | `sniff -> active` inmediato (`14:48:09.338`) | Sin tramas asociadas a Maps |
| **Resultado en Redmi Watch 5 Active** | **Mostrado en pantalla** (texto + *«se envió un sticker»*; recuadros en caracteres no soportados) | **Nada mostrado** (otras apps sí llegaron normalmente en el mismo lapso) |

---

## 8. Diagnóstico

### Evaluación de las hipótesis A–H

| Hipótesis | Veredicto | Evidencia principal | Nivel de confianza |
|---|---|---|---|
| **D. Mi Fitness filtra determinadas categorías o tipos de notificación** | **Causa principal confirmada** | `NotifySyncService` está vivo y enlazado, recibe y despacha notificaciones convencionales (`CallTaskDispatcher type=7`), pero descarta Maps desde su primera publicación (`14:53:01.744`) cuando trae `ONGOING_EVENT \| FOREGROUND_SERVICE \| LOCAL_ONLY \| category=navigation`. | **Alto (~95%)** |
| **G. Incompatibilidad entre la implementación de Maps y la de Xiaomi** | **Causa coadyuvante confirmada** | Maps está diseñado como servicio persistente local con `RemoteViews` y `LOCAL_ONLY`; el receptor de Xiaomi está diseñado solo para alertas discretas no persistentes ni locales, sin soporte de puenteo de navegación. | **Alto (~90%)** |
| **A. Google Maps genera una notificación que no puede transmitirse correctamente** | **Factor desencadenante parcial** | La presencia de `LOCAL_ONLY`, `ONGOING_EVENT`, `FOREGROUND_SERVICE` y `ONLY_ALERT_ONCE` es la que activa el descarte estándar de acompañantes BLE; no obstante, los textos sí existen en `extras`. | **Alto (~90%)** |
| **C. Mi Fitness recibe la notificación, pero no procesa sus actualizaciones** | **Refutada como causa única** | En Escenario B (`14:53:01.744`), **tampoco se despachó la primera notificación nueva** (`numPostedByApp +1`); además, en Escenario A WhatsApp sí se actualizó sobre el mismo `id=1`. *(Sigue siendo prudente comprobar en PoC si las reemisiones repetidas sobre un mismo ID en Mi Fitness requieren rotación de ID o cancelación+reemisión).* | **Alto (~95% de refutación)** |
| **B. Android modifica o limita la notificación antes de Mi Fitness** | **Descartada** | `mSensitiveContent=false`, `vis=PUBLIC`, `importance=HIGH` y `extras.android.title`/`text` íntegros. | **Alto (~95%)** |
| **E. MagicOS interrumpe o restringe en segundo plano** | **Descartada** | `com.xiaomi.wearable` en `mNeverOptimizeApps` y `mStandbyProtectedApps`, bucket `ACTIVE`, 3 procesos vivos y `KeepAliveService` en `FGS` sin cortes. | **Alto (~95%)** |
| **F. El reloj recibe la notificación, pero no la muestra** | **Descartada** | El reloj nunca recibe tramas de Maps: ni `CallTaskDispatcher` encola tareas ni el enlace ACL Bluetooth despierta para Maps. *(Nota aparte: el reloj sí tiene limitación tipográfica en caracteres/emojis no ASCII, observada en Escenario A).* | **Alto (~95%)** |
| **H. No existen evidencias suficientes** | **Descartada** | La correlación temporal milimétrica entre `AggregatedStats`, `mCreationTimeMs`, `logcat` y `shim::btm` aísla el punto exacto de pérdida entre Android `NotificationManagerService` y `CallTaskDispatcher`. | **Alto (~95%)** |

---

## 9. Soluciones posibles

Evaluación ordenada conforme a viabilidad, dificultad y riesgo (sin modificar firmware ni obtener root):

### Alternativa 1: Configuración del teléfono o de Mi Fitness
- **Viabilidad:** **Nula por sí sola.**
- **Evidencia:** Mi Fitness ya tiene habilitado Google Maps en su configuración, `NotifySyncService` activo, permiso `POST_NOTIFICATIONS` en Maps y exención total en MagicOS PowerGenius (`mNeverOptimizeApps`, `mStandbyProtectedApps`). El descarte proviene de las banderas nativas (`ONGOING_EVENT | FOREGROUND_SERVICE | LOCAL_ONLY`) con las que Google Maps compila su notificación, las cuales no son configurables desde los ajustes de usuario de Android ni de Mi Fitness.

### Alternativa 2: Aplicación intermediaria (puente de notificaciones)
- **Viabilidad:** **Alta a nivel técnico (pendiente de prueba funcional en vivo).**
- **Análisis basado en evidencias:**
  - *Acceso público:* Android expone `NotificationListenerService` (`BIND_NOTIFICATION_LISTENER_SERVICE`) sin necesidad de root ni modificación de firmware.
  - *Disponibilidad del texto:* Se verificó en Fases 3 y 6 que Google Maps rellena `extras.android.title` y `extras.android.text` con `mSensitiveContent=false`. *(Queda por validar en una prueba real que esos dos campos contengan siempre la maniobra y la distancia exactas, y no únicamente texto genérico mientras la maniobra viva solo dentro del `RemoteViews`).*
  - *Compatibilidad con Mi Fitness:* El Escenario A demuestra que toda notificación convencional sin `ONGOING_EVENT`/`FOREGROUND_SERVICE`/`LOCAL_ONLY` y habilitada en Mi Fitness entra por `NotifySyncService` → `CallTaskDispatcher(type=7, id=1)` → reloj.
  - *Restricciones Android 15/16:* Si la app intermediaria se instala fuera de Play Store (APK lateral), Android 15/16 bloquea `BIND_NOTIFICATION_LISTENER_SERVICE` bajo *"Ajustes restringidos"* hasta que el usuario lo autorice manualmente en Información de la app; si proviene de Play Store, el permiso se otorga en el menú estándar de Acceso a notificaciones.

### Alternativa 3: Automatización Android (MacroDroid / Tasker + AutoNotification)
- **Viabilidad:** **Alta como prueba de concepto rápida; media para uso diario.**
- **Ventajas:** Permite validar en minutos sin escribir código si el texto leído de `com.google.android.apps.maps` contiene el giro y la distancia, y si al reemitirlo como notificación convencional aparece en el Redmi Watch 5 Active.
- **Requisitos técnicos imprescindibles (derivados del diagnóstico):**
  1. **Control de frecuencia (*debounce* / cambio real):** Maps generó `93` actualizaciones en ~2 minutos; reenviar todas saturaría el reloj y la batería. Solo debe reemitirse cuando cambie el texto relevante o tras un umbral de tiempo.
  2. **Sanitización de texto:** En el Escenario A el reloj mostró recuadros vacíos ante ciertos caracteres/emojis; conviene limpiar flechas Unicode o emojis sustituyéndolos por texto ASCII claro (p. ej. `[DER]`, `[IZQ]`, `200 m`).
  3. **Protección en MagicOS:** Deberá añadirse la app de automatización al equivalente de inicio automático / no optimización en MagicOS.
  4. **Estrategia de ID:** Probar si actualizar una notificación puente existente dispara `CallTaskDispatcher` o si conviene usar cancelación previa o rotación de ID para forzar cada alerta en el reloj.

### Alternativa 4: Desarrollo personalizado (aplicación Android ligera dedicada)
- **Viabilidad:** **Alta a mediano plazo, solo recomendable después de superar la prueba de concepto de las Alternativas 2/3.**
- **Justificación:** No debe desarrollarse aún hasta confirmar empíricamente qué texto exacto exponen `android.title` / `android.text` (y, si faltara el icono/flecha de giro, si es necesario inspeccionar los `TextView`/`ImageView` del `RemoteViews` local en memoria mediante `NotificationListenerService`).
- **Ventajas frente a automatización genérica:** Cero telemetría ni permisos innecesarios (solo `BIND_NOTIFICATION_LISTENER_SERVICE` y `POST_NOTIFICATIONS`), filtrado estricto para ignorar cualquier otra app, deduplicación inteligente por cambio de maniobra/distancia, normalización tipográfica para la fuente del Redmi Watch 5 Active y menor consumo de memoria que una suite completa de automatización.

### Alternativa 5: Visualización de mapa en el reloj
- **Funcionalidad oficial:** **No existe** soporte oficial de mapas ni navegación de Google Maps en el firmware RTOS propietario del Redmi Watch 5 Active.
- **Aplicaciones de terceros:** **Inviable.** A diferencia de Wear OS o relojes con tienda de apps abierta (como ciertos Amazfit/Zepp OS), este modelo no permite instalar aplicaciones independientes ni recibir flujos gráficos de mapa mediante Mi Fitness.
- **Soluciones experimentales:** **Solo texto / indicadores básicos** vía notificaciones puenteadas; no permiten renderizar un mapa simplificado.
- **Modificaciones de firmware:** **Descartada** por las reglas de seguridad del proyecto, riesgo de inutilización irreversible (*brick*) y pérdida de integridad del dispositivo.

---

## 10. Limitaciones técnicas

1. **Verbosidad release de Mi Fitness (`3.60.0i`):** La aplicación solo escribe mensajes `E/` en `logcat`, por lo que el código condicional exacto dentro de `NotifySyncService` (si filtra primero `LOCAL_ONLY`, `ONGOING_EVENT`, `FOREGROUND_SERVICE` o `category=navigation`) se infiere de la correlación experimental y no de trazas internas de depuración.
2. **Protocolo propietario y firmware del reloj:** El contenido binario transmitido por el socket RFCOMM `00001101` y la lógica interna de renderizado del RTOS del Redmi Watch 5 Active no son accesibles mediante ADB.
3. **Privacidad en el diagnóstico:** Por diseño de solo lectura y anonimización, se registraron las longitudes de `android.title` y `android.text` sin capturar su texto literal de direcciones reales; queda pendiente validar en una prueba de campo que ambos campos contengan siempre la instrucción y distancia completas.
4. **Servicios MagicOS opacos:** `IAwareCMSService`, `IAwareSdkService`, `system.hsmcore` y `HnCollieService` no devuelven salida mediante `adb shell dumpsys` sin privilegios del sistema; sin embargo, `dumpsys powergenius ApplistMgr` y la ejecución continua de `PID 12354` sí demostraron que Mi Fitness no está restringido.
5. **Ausencia de `notification_enqueue` en `logcat -b events`:** Esta compilación de Android 16 / MagicOS 10 no expone eventos de encolado en el búfer `events`; el conteo exacto se obtuvo mediante `AggregatedStats` de `dumpsys notification`.

---

## 11. Recomendación final

**Probar primero una validación mínima no invasiva mediante automatización (Alternativa 3, p. ej., MacroDroid desde Google Play Store)** antes de escribir una aplicación personalizada:

1. **Por qué empezar ahí:** No requiere compilar código ni habilitar instalaciones de orígenes desconocidos (evita el bloqueo de *Ajustes restringidos* de Android 16), permite comprobar en pocos minutos si `android.title` + `android.text` de Google Maps contienen la dirección y distancia exactas de cada giro, y valida en vivo si el Redmi Watch 5 Active muestra y actualiza correctamente una notificación convencional reemitida con texto limpio (sin `ONGOING_EVENT`, `FOREGROUND_SERVICE` ni `LOCAL_ONLY`).
2. **Criterio para pasar a Alternativa 4 (app dedicada):** Solo si la prueba de concepto confirma que:
   - Los datos de giro y distancia están disponibles y son legibles de forma estable, y
   - Se necesita mejor ergonomía, menor consumo, limpieza de caracteres o extracción adicional desde `RemoteViews` si `extras` resultara incompleto.

---

## 12. Comandos ejecutados

Todos los comandos se ejecutaron en **modo de solo lectura** mediante ADB inalámbrico (`-s <LOCAL_IP>:<PORT>`):

### Fase 1: Entorno, dispositivo y paquetes
- `adb version`, `adb devices -l`, `adb pair <LOCAL_IP>:<PAIR_PORT> <CODE>`, `adb connect <LOCAL_IP>:<PORT>` — Verificación de herramienta y conexión inalámbrica.
- `adb -s <SERIAL> shell getprop` y `settings get global adb_enabled / adb_wifi_enabled` — Identificación de hardware, Android 16 (API 36), MagicOS 10.0.0 y estado de depuración.
- `adb -s <SERIAL> shell pm list packages -f` — Descubrimiento de paquetes reales (`com.google.android.apps.maps` y `com.xiaomi.wearable`).
- `adb -s <SERIAL> shell dumpsys package <pkg>` — Verificación de versiones, `targetSdk`, instalador y estado en `User 0`.

### Fase 2: Permisos, notificaciones y MagicOS
- `adb -s <SERIAL> shell settings get secure enabled_notification_listeners` / `enabled_notification_assistant` — Comprobación del listener activo.
- `adb -s <SERIAL> shell dumpsys companiondevice` — Verificación de asociación activa con el reloj.
- `adb -s <SERIAL> shell dumpsys notification | python scripts/parse_dumpsys_notification.py` — Inspección de canales de Maps/Mi Fitness, listeners activos y estadísticas.
- `adb -s <SERIAL> shell appops get <pkg>` — Verificación de `RUN_IN_BACKGROUND`, `POST_NOTIFICATION`, `POST_PROMOTED_NOTIFICATIONS` y `RECEIVE_SENSITIVE_NOTIFICATIONS`.
- `adb -s <SERIAL> shell dumpsys deviceidle whitelist`, `dumpsys deviceidle get deep/light`, `am get-standby-bucket`, `cmd app_hibernation get-state` — Estado de ahorro Doze e hibernación.
- `adb -s <SERIAL> shell dumpsys power`, `dumpsys batterystats com.xiaomi.wearable`, `dumpsys pgservice`, `dumpsys powergenius <submódulo>` — Auditoría de PowerGenius (`mNeverOptimizeApps`, `mStandbyProtectedApps`) y restricciones MagicOS.

### Fase 3 y Fase 4: Google Maps y Xiaomi Mi Fitness
- `adb -s <SERIAL> shell dumpsys notification | python scripts/parse_maps_nav_notif.py` — Captura estructural anonimizada en `T=0s`, `T=6s` y `T=10s` (`NotificationRecord` y `AggregatedStats`).
- `adb -s <SERIAL> shell ps -A -o PID,PPID,USER,S,RSS,NAME` y `pidof` — Inventario de procesos activos (`:device`, `:persistent`, principal y Maps).
- `adb -s <SERIAL> shell dumpsys activity services` / `service` — Verificación de `LiveTripsService`, `KeepAliveService` y `NotifySyncService`.
- `adb -s <SERIAL> logcat -b crash -d -v time` y `dumpsys dropbox` — Verificación de ausencia de fallos.
- `adb -s <SERIAL> logcat -b main -d -v time --pid=<PID>` con `scripts/analyze_mifitness_logcat.py` — Inventario de trazas de `NotifySyncService` y `CallTaskDispatcher`.

### Fase 5 y Fase 6: Bluetooth y experimento controlado
- `adb -s <SERIAL> shell dumpsys bluetooth` y `dumpsys bluetooth_manager | python scripts/parse_bluetooth_dumpsys.py` — Estado de adaptador, perfiles, sockets RFCOMM `00001101` y transiciones ACL (`shim::btm`).
- `adb -s <SERIAL> shell date +%s%3N` — Sincronización exacta de reloj del dispositivo para cruzar `mCreationTimeMs` y `mUpdateTimeMs` con `logcat -T` y eventos Bluetooth ACL entre Escenario A y Escenario B.
