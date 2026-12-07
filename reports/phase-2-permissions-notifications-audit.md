# Informe de Fase 2: Auditoría de permisos, notificaciones y gestión de energía

## 1. Alcance y cumplimiento
- **Modo de operación:** Solo lectura (`settings get`, `dumpsys`, `appops get`, `am get-standby-bucket`, `cmd app_hibernation get-state`, `pidof`). No se modificó ninguna configuración, permiso ni lista blanca.
- **Privacidad:** Se omitieron textos privados de notificaciones, direcciones MAC completas y listas de aplicaciones de terceros no relacionadas. Evidencias filtradas en [`logs/phase-2-dumpsys-filtered.txt`](../logs/phase-2-dumpsys-filtered.txt).

## 2. Auditoría de Google Maps (`com.google.android.apps.maps`, UID `10145`)

### 2.1 Estado general y canales de notificación
- **Estado global de la app:** `importance=DEFAULT`, `userSet=true`, `POST_NOTIFICATION=allow`.
- **Delegación:** `Delegate: com.google.android.gms (10041) enabled=true`.
- **Grupo de navegación:** `NotificationChannelGroup{mId='NAVIGATION', mName=Funciones de los mapas, mBlocked=false}`.
- **Canales clave observados** (en `dumpsys notification` sin `--noredact` los nombres de canal aparecen truncados por Android):
  - `1_foreground_1` (`mName=Nav...`): `mImportance=4` (HIGH, elevado respecto a `mOriginalImp=3`), `mUserVisibleTaskShown=true`, `mSound=null`, `mVibrationEnabled=false`.
  - `1_2` (`mName=Act...`): `mImportance=4` (HIGH), `mUserVisibleTaskShown=true`, `mSound=null`, `mVibrationEnabled=false`.
  - `1550` (`mName=Rut...`): `mImportance=4` (`mOriginalImp=2`), `mSound=null`.
  - `1552` (`mName=Trá...`): `mImportance=2` (LOW), `mSound=null`.
  - `889011378_HIGH` (`mImportance=4`), `889011378_DEFAULT` (`mImportance=4`, `mOriginalImp=3`), `889011378_LOW` (`mImportance=4`, `mOriginalImp=2`), `611505358_HIGH` (`mImportance=4`), `611505358_LOW` (`mImportance=2`).
- **Notificaciones activas en reposo:** 0 (sin navegación iniciada durante la Fase 2; histórico `numEnqueuedByApp=40`).

### 2.2 Permisos de Google Maps (normales vs. especiales)
- **Permisos estándar / runtime:** `POST_NOTIFICATIONS=granted`, `ACCESS_FINE_LOCATION=granted`, `ACCESS_COARSE_LOCATION=granted`, `ACCESS_BACKGROUND_LOCATION=false` (solo ubicación en primer plano/uso), `BLUETOOTH_CONNECT=false`, `BLUETOOTH_SCAN=false`.
- **Permiso / AppOp Android 16 a vigilar:**
  - `dumpsys package` muestra `android.permission.POST_PROMOTED_NOTIFICATIONS: granted=true, flags=[USER_SET]`.
  - Sin embargo, `appops get com.google.android.apps.maps` muestra `POST_PROMOTED_NOTIFICATIONS: ignore` (`default; rejectTime=+5d6h51m58s180ms ago`).
  - Esto se investigará empíricamente en la **Fase 3** para comprobar qué estilo y banderas (`NotificationRecord`, `flags`, `extras`, estilo/progreso o actualizaciones sobre el mismo ID) genera realmente Google Maps durante una navegación activa.

## 3. Auditoría de Xiaomi Mi Fitness (`com.xiaomi.wearable`, UID `10303`)

### 3.1 Distinción de permisos
1. **Permisos normales / de instalación:**
   - `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_HEALTH`, `FOREGROUND_SERVICE_DATA_SYNC`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_NOTIFICATION_POLICY`: todos `granted=true`.
   - `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `REQUEST_COMPANION_PROFILE_WATCH`, `REQUEST_COMPANION_RUN_IN_BACKGROUND`, `REQUEST_COMPANION_USE_DATA_IN_BACKGROUND`, `REQUEST_COMPANION_START_FOREGROUND_SERVICES_FROM_BACKGROUND`: todos `granted=true`.
2. **Permisos en tiempo de ejecución (runtime):**
   - `POST_NOTIFICATIONS=granted`, `BLUETOOTH_CONNECT=granted`, `BLUETOOTH_SCAN=granted`, `ACCESS_FINE_LOCATION=granted`, `ACCESS_COARSE_LOCATION=granted`, `ACCESS_BACKGROUND_LOCATION=granted`, `READ_PHONE_STATE=granted`, `READ_CONTACTS=granted`, `READ_CALL_LOG=granted`, `READ_SMS=granted`.
3. **Permisos especiales de Android y AppOps:**
   - **Acceso a notificaciones (`BIND_NOTIFICATION_LISTENER_SERVICE`):** HABILITADO y ACTIVO en `enabled_notification_listeners` para `com.xiaomi.wearable/com.xiaomi.wearable.home.devices.ble.sync.NotifySyncService` (usuario `0`).
   - *Hallazgo secundario:* el paquete también declara `com.google.android.libraries.wear.companion.notification.service.CompanionNotificationListenerService` (de la librería Wear Companion), pero el servicio activo enlazado por Mi Fitness es `NotifySyncService`.
   - **Companion Device Manager (`dumpsys companiondevice`):** Asociación activa `mId=8` para `Redmi Watch 5 Active 566C`, `mRevoked=false`, `mPending=false`, conectado actualmente (`Connected Bluetooth Devices: id=8, pkg=u0/com.xiaomi.wearable`, `isPrimary=true`).
   - **`RECEIVE_SENSITIVE_NOTIFICATIONS` (AppOp):** `ignore` (`rejectTime=+5d21h23m54s`). Android 15/16 restringe la lectura de notificaciones marcadas como sensibles (p. ej. códigos OTP/2FA) a listeners no exentos; en Fase 3 se verificará si Google Maps marca sus notificaciones como `mSensitiveContent=true` o `false`.
   - **`RUN_IN_BACKGROUND` / `RUN_ANY_IN_BACKGROUND` / `POST_NOTIFICATION`:** `allow` (por defecto). `START_FOREGROUND`: `allow (running)`. `RAPID_CLEAR_NOTIFICATIONS_BY_LISTENER`: `allow`.

### 3.2 Estado de batería, hibernación y procesos en vivo
- **App Standby Bucket:** `10` (`ACTIVE`) para `com.xiaomi.wearable`; `40` (`RARE`) para `com.google.android.apps.maps` en reposo; hibernación `false` en ambos.
- **Doze Whitelist AOSP (`dumpsys deviceidle whitelist`):** **Ninguna de las dos aplicaciones** figura en la lista blanca estándar de Doze (`Total whitelist lines: 66`), aunque `deep=INACTIVE` y `light=INACTIVE` al momento de la auditoría.
- **Procesos activos de Mi Fitness:**
  - `12354:com.xiaomi.wearable:device/u0a303` (`cur=FGS`, `cached=false`): aloja `KeepAliveService` (`isForeground=true`, `foregroundId=1001`, `types=0x18`), `WearableXmsService`, `WeatherLocationService` y **`NotifySyncService`**, el cual mantiene enlace activo del sistema (`c:android`, `ConnectionRecord ... CR FGS !PRCP`, `tempAllowListReason: SYSTEM_ALLOW_LISTED`, activo desde hace `8d 3h`, última actividad `-12m10s`).
  - `18573:com.xiaomi.wearable:persistent/u0a303` (`cur=IMPF`, `cached=false`): aloja `WearCompanionDeviceService` enlazado por `system`.
  - `18406:com.xiaomi.wearable/u0a303` (`cur=SVC`, `cached=false`).
- **`batterystats` (`u0a303`):** `fgs: 8.58 (5h 18m 30s)`, confirmando ejecución sostenida de servicio en primer plano.

## 4. Configuraciones gestionadas por MagicOS (Honor)
- **Ahorro de energía global (`dumpsys power` / `settings`):** `power_saving_on=0`, `mDeviceIdleMode=false`, `mLightDeviceIdleMode=false`, `hsm_powermanager=1`, `hsm_protect_app=1`.
- **Honor PowerGenius (`dumpsys powergenius ApplistMgr` / `AppManager`):**
  - `mNeverOptimizeApps`: **incluye explícitamente a `com.xiaomi.wearable`**.
  - `mStandbyProtectedApps`: **incluye explícitamente a `com.xiaomi.wearable`**.
  - `mUnallowedHighPowerNotification`: vacío (`[]`).
  - `com.google.android.apps.maps` figura en `mSmartOptimizeApps` y `mStandbyUnprotectedApps` (comportamiento normal cuando no está en uso; durante la navegación corre en primer plano/FGS).
- **Limitaciones de lectura vía ADB en MagicOS 10:** `dumpsys IAwareCMSService`, `IAwareSdkService`, `system.hsmcore` y `HnCollieService` no devuelven salida por consola shell (`dumpsys` vacío sin privilegios del sistema), mientras que `pgservice` y `powergenius` sí exponen estado parcial.

## 5. Comandos ejecutados (solo lectura)
- `adb -s <SERIAL> shell settings get secure enabled_notification_listeners` y `enabled_notification_assistant`
- `adb -s <SERIAL> shell dumpsys companiondevice`
- `adb -s <SERIAL> shell dumpsys notification` (filtrado por script `scripts/parse_dumpsys_notification.py` y `Select-String`)
- `adb -s <SERIAL> shell dumpsys package com.xiaomi.wearable` y `com.google.android.apps.maps`
- `adb -s <SERIAL> shell appops get com.xiaomi.wearable` y `com.google.android.apps.maps`
- `adb -s <SERIAL> shell dumpsys deviceidle whitelist` y `dumpsys deviceidle get deep/light`
- `adb -s <SERIAL> shell am get-standby-bucket` y `cmd app_hibernation get-state`
- `adb -s <SERIAL> shell pidof`, `dumpsys activity services com.xiaomi.wearable`, `dumpsys activity p com.xiaomi.wearable`
- `adb -s <SERIAL> shell service list`, `dumpsys power`, `dumpsys batterystats com.xiaomi.wearable`
- `adb -s <SERIAL> shell dumpsys pgservice`, `dumpsys powergenius <módulo>` (`AppManager`, `CachedFreezerManager`, `AppsPower`, `AbnormalCtrlPolicy`, `ApplistMgr`)
- `adb -s <SERIAL> shell settings list system` y `settings list secure` (filtrados por energía/notificaciones)

## 6. Estado actualizado de las hipótesis (A–H)
- **Hipótesis E (MagicOS interrumpe o restringe a Mi Fitness en segundo plano): PIERDE PESO (baja probabilidad como causa principal).** Evidencia: `com.xiaomi.wearable` está en `mNeverOptimizeApps` y `mStandbyProtectedApps` de PowerGenius, en bucket `ACTIVE` (`10`), con `KeepAliveService` en `FGS` continuo y `NotifySyncService` enlazado por el sistema (`SYSTEM_ALLOW_LISTED`, sin hibernación). *(Queda pendiente confirmar en Fase 4/6 que no haya congelamiento puntual con pantalla apagada).*
- **Hipótesis A, B, C, D, F, G, H: ABIERTAS.** Especial foco en:
  - **A / C / D / G:** Qué tipo de notificación publica Google Maps en Android 16 (persistente/ongoing, actualización sobre mismo ID, `MediaStyle`/custom/promoted/sensitive, importancia/banderas) y cómo reacciona `NotifySyncService` ante actualizaciones sucesivas.
  - **B:** Verificar en Fase 3 si `mSensitiveContent=true` (por `RECEIVE_SENSITIVE_NOTIFICATIONS=ignore` en Mi Fitness) o alguna bandera de Android 16 oculta/bloquea el contenido hacia el listener.
