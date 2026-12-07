# Prueba de concepto (Opción 2): Validación con MacroDroid

## 1. Objetivo
Validar mediante una regla de automatización mínima si la reemisión de la notificación activa de Google Maps como una notificación convencional (sin `ONGOING_EVENT`, `FOREGROUND_SERVICE` ni `LOCAL_ONLY`) atraviesa `NotifySyncService` en Xiaomi Mi Fitness y se muestra en el Xiaomi Redmi Watch 5 Active.

## 2. Verificación del entorno en Android (solo lectura)
- **Paquete:** `com.arlosoft.macrodroid` (`versionName=6.2.9`, `PID 28007`).
- **Servicio de escucha:** `NotificationServiceOreo` activo y enlazado en `Live notification listeners` (`user 0`), junto a `NotifySyncService` de Mi Fitness.
- **Permisos:** `POST_NOTIFICATIONS=granted` y acceso en Mi Fitness habilitado para MacroDroid.

## 3. Resultados observados

### Ejecución 1 (validación de canal y tokens)
- MacroDroid capturó la notificación activa de Google Maps (`android.title` real con `length=39`) y publicó notificaciones convencionales `AUTO_CANCEL` (`id=20000010`, `20000011`, `bigContentView=null`, `mSensitiveContent=false`).
- Mi Fitness despachó inmediatamente cada notificación por `NotifySyncService` → `CallTaskDispatcher(enqueue: call type = 7, id = 1)` → enlace Bluetooth ACL (`sniff -> active`) → **Redmi Watch 5 Active**.
- *Observación:* El cuerpo mostró literalmente `[not_text ]` (`length=10`) debido a que en MacroDroid la variable mágica del cuerpo corresponde a `[notification]`, y el reloj recibió una ráfaga continua de notificaciones cada `1–3 s`.

### Ejecución 2 (token corregido a `[notification]`)
- Al corregir la variable mágica, **el Redmi Watch 5 Active mostró correctamente tanto el título como el mensaje real de navegación de Google Maps**.
- *Limitación confirmada:* Incluso activando la opción *«Evitar múltiples disparadores»*, las notificaciones se repitieron continuamente en el reloj porque Google Maps refresca su `NotificationRecord` cada pocos segundos con variaciones menores de tiempo o distancia que una macro simple no deduplica semánticamente.

## 4. Conclusión y paso a la Opción 3
1. **Mecanismo 100 % validado:** `NotificationListenerService` sobre `com.google.android.apps.maps` → reemisión como notificación convencional `AUTO_CANCEL` → Mi Fitness → Redmi Watch 5 Active **funciona de extremo a extremo sin modificar firmware ni root**.
2. **Necesidad técnica de la Opción 3:** Para que la solución sea utilizable en trayectos reales sin saturar el reloj, se justifica crear una aplicación puente mínima dedicada (`Maps Watch Bridge`) con:
   - Deduplicación exacta de `(título, texto)`.
   - Normalización de maniobra (ignorar pequeños cambios numéricos de distancia/ETA bajo un *cooldown* configurable, dejando pasar de inmediato cambios reales de giro/calle).
   - Limpieza tipográfica de flechas/emojis para evitar recuadros vacíos en la fuente del reloj.
