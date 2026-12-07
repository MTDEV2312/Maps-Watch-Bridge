# Prueba de concepto (Opción 3): Aplicación dedicada Maps Watch Bridge

## 1. Arquitectura y principios de seguridad
Se construyó, compiló localmente (JDK + Android SDK `android-36` / `build-tools 36.0.0`, sin dependencias externas) e instaló la aplicación mínima **`Maps Watch Bridge`** (`com.diagnostic.mapswatchbridge`, `0.1.0-poc`, `16856 bytes`, firma APK v2/v3).

- **Superficie mínima de permisos:** Únicamente `android.permission.POST_NOTIFICATIONS` y `android.permission.BIND_NOTIFICATION_LISTENER_SERVICE`. Sin permisos de Internet, ubicación, contactos, SMS ni almacenamiento.
- **Privacidad:** No persiste rutas, destinos ni texto de notificaciones; únicamente almacena en `SharedPreferences` el estado de activación, el *cooldown* elegido y los contadores numéricos (`Forwarded` / `Suppressed`).
- **Lógica de filtrado (`MapsBridgeListenerService`):**
  1. Escucha exclusivamente eventos de `com.google.android.apps.maps` con `category=navigation` o `FLAG_ONGOING_EVENT`.
  2. Extrae `extras.android.title` y `extras.android.text` (con respaldo en `EXTRA_BIG_TEXT` / `EXTRA_SUB_TEXT`), normalizando flechas Unicode (`->`, `<-`, `^`, `v`) y filtrando emojis/glifos no soportados por la fuente del Redmi Watch 5 Active (`NavSanitizer`).
  3. Aplica deduplicación exacta `(título, texto)` y normalización de maniobra (`buildManeuverKey`): los cambios menores de distancia/ETA quedan sujetos a un *cooldown* configurable (`10 s` por defecto; opciones `5 s`, `20 s` o *solo cambios de giro*), mientras que un cambio real de maniobra o calle pasa con *debounce* mínimo de `1.5 s`.
  4. Reemite una notificación convencional (`AUTO_CANCEL`, sin `ONGOING_EVENT`, `FOREGROUND_SERVICE`, `LOCAL_ONLY` ni `RemoteViews`), cancelando la alerta puente previa para mantener limpia la barra del teléfono y rotando el ID para garantizar el despacho en `NotifySyncService`.

## 2. Evidencia de prueba en vivo (HONOR X6b + Redmi Watch 5 Active)

### 2.1 Reducción de ruido frente a Google Maps
- En el intervalo de prueba tras habilitar el servicio, `com.google.android.apps.maps` acumuló `numEnqueuedByApp=565` (`+186` eventos respecto a la línea base `379`).
- `com.diagnostic.mapswatchbridge` solo emitió **`6` notificaciones reales hacia el reloj** (`numPostedByApp` pasó de `2` tras el botón de prueba a `8` al finalizar la prueba de ruta), suprimiendo más del `96 %` de los refrescos repetitivos.
- La notificación activa conservada (`id=41006`, `flags=AUTO_CANCEL`, `android.title` `length=38`, `android.text` `length=35`, `bigContentView=null`, `mSensitiveContent=false`) mantuvo una única tarjeta visible en el teléfono.

### 2.2 Latencia punta a punta medida por reloj del dispositivo (`id=41006`)
- **`15:34:11.363 -05:00`** (`mCreationTimeMs=1796675651363`): `Maps Watch Bridge` publica la notificación convencional `id=41006`.
- **`15:34:11.371` (`+8 ms`):** Mi Fitness `NotifySyncService` (`PID 12354`) recibe la notificación.
- **`15:34:11.473` (`+110 ms`):** `CallTaskDispatcher` encola `enqueue: call type = 7, id = 1`.
- **`15:34:11.478` (`+115 ms`):** Bluetooth (`shim::btm`, `<WATCH_MAC_566C_MASKED>`) despierta el enlace ACL (`sniff -> active`) y transmite por RFCOMM `00001101`.

### 2.3 Resultado físico en el reloj
El usuario confirmó que en el **Redmi Watch 5 Active** apareció una réplica fiel de la información de navegación enviada por Google Maps, sin el bombardeo continuo observado en la prueba con MacroDroid.

## 3. Recomendaciones operativas para uso diario en MagicOS
1. En **Maps Watch Bridge** → **Open App Info** → **Batería / Inicio de aplicaciones**, configurar gestión manual con ejecución en segundo plano (de forma análoga a Mi Fitness) para evitar que PowerGenius cierre el proceso `MapsBridgeListenerService` cuando la pantalla permanezca apagada durante trayectos largos.
2. Pausar o desinstalar MacroDroid si ya no se utiliza, para evitar notificaciones duplicadas.

## 4. Artefactos de código y compilación
- Código fuente: [`maps-watch-bridge/`](../maps-watch-bridge/)
- Script de compilación local: [`scripts/build_bridge_apk.ps1`](../scripts/build_bridge_apk.ps1)
