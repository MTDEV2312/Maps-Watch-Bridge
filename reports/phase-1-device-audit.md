# Informe de Fase 1: Auditoría del dispositivo y paquetes

## 1. Alcance y cumplimiento
- **Modo de operación:** Solo lectura (sin modificaciones de configuración, permisos, datos ni cachés).
- **Anonimización:** Se omiten identificadores de serie, GUID de emparejamiento, direcciones IP locales exactas y nombres de redes privadas.

## 2. Identidad del dispositivo y sistema operativo

| Propiedad | Valor observado |
|---|---|
| Fabricante (`ro.product.manufacturer`) | `HONOR` |
| Marca (`ro.product.brand`) | `HONOR` |
| Modelo (`ro.product.model`) | `JDY-LX3P` |
| Nombre comercial (`ro.config.marketing_name`) | `HONOR X6b` |
| Dispositivo (`device` en `adb devices -l`) | `HNJDY-M1` |
| Versión de Android (`ro.build.version.release`) | `16` |
| Nivel de API (`ro.build.version.sdk`) | `36` |
| Versión de MagicOS (`ro.build.version.magic`) | `MagicOS_10.0.0` (`System 10.0.0(3QVG)`, `ro.build.magic_api_level=42`, `ro.build.magic_lite.enable=true`) |
| Número de compilación (`ro.build.display.id`) | `JDY-L43P 10.0.0.186(C605E7R2P2)` |
| Parche de seguridad (`ro.build.version.security_patch`) | `2026-11-01` |

## 3. Estado de depuración y conexión ADB

| Parámetro | Valor observado |
|---|---|
| Estado en `adb devices -l` | `device` (conexión vía Depuración inalámbrica en `<LOCAL_IP>:<PORT>`) |
| Depuración USB (`settings get global adb_enabled`) | `0` (deshabilitada) |
| Depuración inalámbrica (`settings get global adb_wifi_enabled`) | `1` (habilitada) |

## 4. Paquetes identificados

Los nombres de paquete fueron descubiertos mediante `pm list packages -f` y verificados con `dumpsys package` (usuario principal `User 0`):

| Aplicación | Nombre de paquete | `versionName` | `versionCode` | `minSdk` / `targetSdk` | Instalador | Estado (`User 0`) | Última actualización |
|---|---|---|---|---|---|---|---|
| Google Maps | `com.google.android.apps.maps` | `26.48.01.1027729593` | `1068905304` | `32` / `37` | `com.android.vending` | `installed=true`, `stopped=false`, `iAwareStopped=false`, `enabled=1` | `2026-12-05 17:48:05` |
| Xiaomi Mi Fitness | `com.xiaomi.wearable` | `3.60.0i` | `360000` | `26` / `36` | `com.android.vending` | `installed=true`, `stopped=false`, `iAwareStopped=false`, `enabled=0` (estado por defecto habilitado) | `2026-11-17 07:03:43` |

*Nota adicional:* `dumpsys package com.google.android.apps.maps` también reporta la entrada base del sistema (`versionName=26.21.01.916832833`, `versionCode=1068590318`, `targetSdk=36`) reemplazada por la actualización de Play Store. Además, existe instalado `com.xiaomi.smarthome` (Xiaomi Home) y `com.hihonor.fitness.healthservice`, sin relación directa con el emparejamiento de Mi Fitness salvo verificación posterior si fuera necesario.

## 5. Comandos ejecutados (solo lectura)
- `adb pair <LOCAL_IP>:<PAIR_PORT> <CODE>` — Emparejamiento inicial de depuración inalámbrica.
- `adb connect <LOCAL_IP>:<PORT>` — Conexión ADB al dispositivo.
- `adb devices -l` — Verificación del estado `device` y propiedades básicas de transporte.
- `adb -s <SERIAL> shell ... getprop / settings get global` — Lectura de fabricante, modelo, versión de Android, API, compilación, parche de seguridad, estado de depuración USB e inalámbrica.
- `adb -s <SERIAL> shell getprop` (filtrado por MagicOS/Honor) — Verificación de versión y nivel de API de MagicOS.
- `adb -s <SERIAL> shell pm list packages -f` — Descubrimiento de paquetes de Google Maps y Xiaomi Mi Fitness.
- `adb -s <SERIAL> shell dumpsys package <pkg>` — Inspección de versiones, SDK objetivo, instalador y estado de ejecución.

## 6. Estado de las hipótesis (A–H)
Todas las hipótesis (`A` a `H`) permanecen **abiertas**. La Fase 1 confirma el entorno base (Android 16 / API 36, MagicOS 10.0.0 Lite, Google Maps `targetSdk=37` y Mi Fitness `3.60.0i` con `targetSdk=36`), pero aún no aporta evidencia sobre permisos, canales de notificación, restricciones en segundo plano o procesamiento de notificaciones.
