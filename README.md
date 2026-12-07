# Diagnóstico de notificaciones de navegación de Google Maps en Redmi Watch 5 Active

## Objetivo
Investigar, mediante evidencias obtenidas directamente del dispositivo, por qué las indicaciones de navegación de Google Maps se muestran en la barra de notificaciones del Honor X6b (MagicOS), pero no se visualizan en el Xiaomi Redmi Watch 5 Active conectado a través de Xiaomi Mi Fitness, y evaluar alternativas viables sin modificar el firmware ni vulnerar la seguridad del teléfono.

## Estructura del proyecto
- `reports/`: Informes de diagnóstico por fase e [informe técnico final](reports/final-diagnostic-report.md).
- `logs/`: Registros filtrados y anonimizados (`logcat`, `dumpsys`).
- `evidence/`: Capturas de pantalla no sensibles (no requeridas en esta investigación al haberse obtenido toda la evidencia vía ADB).
- `scripts/`: Scripts de diagnóstico utilizados en Python.
- `experiments/`: Resultados de pruebas controladas ([Escenario A vs. Escenario B](experiments/phase-6-controlled-experiment.md)).

## Restricciones de seguridad y privacidad
- Operación realizada estrictamente en modo de solo lectura.
- No se modificaron configuraciones, permisos, datos ni cachés.
- No se desinstalaron aplicaciones, no se desbloqueó el bootloader, no se obtuvo acceso root y no se modificó el firmware del reloj.
- Todos los registros e informes están anonimizados (sin direcciones MAC completas, IP privadas, números de serie, códigos de emparejamiento, destinos de navegación ni contenido personal).

## Estado de las fases

| Fase | Descripción | Estado |
|---|---|---|
| Fase 1 | Auditoría de herramientas y dispositivo | Completada |
| Fase 2 | Auditoría de permisos y notificaciones | Completada |
| Fase 3 | Análisis de Google Maps | Completada |
| Fase 4 | Análisis de Xiaomi Mi Fitness | Completada |
| Fase 5 | Análisis de Bluetooth | Completada |
| Fase 6 | Experimento controlado (Escenario A vs. B) | Completada |
| Fase 7 | Identificación del punto de fallo (Hipótesis A–H) | Completada |
| Fase 8 | Investigación de soluciones | Completada |
| Fase 9 | Informe técnico final | Completada |

## Índice de artefactos generados
- **Informe final:** [reports/final-diagnostic-report.md](reports/final-diagnostic-report.md)
- **Informes por fase:**
  - [reports/phase-1-device-audit.md](reports/phase-1-device-audit.md)
  - [reports/phase-2-permissions-notifications-audit.md](reports/phase-2-permissions-notifications-audit.md)
  - [reports/phase-3-google-maps-analysis.md](reports/phase-3-google-maps-analysis.md)
  - [reports/phase-4-mifitness-analysis.md](reports/phase-4-mifitness-analysis.md)
  - [reports/phase-5-bluetooth-analysis.md](reports/phase-5-bluetooth-analysis.md)
- **Experimentos:**
  - [experiments/phase-6-controlled-experiment.md](experiments/phase-6-controlled-experiment.md) (Escenario A vs. Escenario B)
  - [experiments/poc-option2-macrodroid.md](experiments/poc-option2-macrodroid.md) (PoC Opción 2: MacroDroid)
  - [experiments/poc-option3-maps-watch-bridge.md](experiments/poc-option3-maps-watch-bridge.md) (PoC Opción 3: Maps Watch Bridge)
- **Aplicación puente (Opción 3):** [`maps-watch-bridge/`](maps-watch-bridge/) y script de compilación [`scripts/build_bridge_apk.ps1`](scripts/build_bridge_apk.ps1)
- **Registros anonimizados:** [logs/phase-2-dumpsys-filtered.txt](logs/phase-2-dumpsys-filtered.txt), [logs/phase-3-maps-navigation.txt](logs/phase-3-maps-navigation.txt), [logs/phase-4-mifitness-analysis.txt](logs/phase-4-mifitness-analysis.txt), [logs/phase-5-bluetooth-analysis.txt](logs/phase-5-bluetooth-analysis.txt), [logs/phase-6-experiment-ab.txt](logs/phase-6-experiment-ab.txt)
- **Scripts de análisis:** [scripts/parse_dumpsys_notification.py](scripts/parse_dumpsys_notification.py), [scripts/parse_maps_nav_notif.py](scripts/parse_maps_nav_notif.py), [scripts/analyze_mifitness_logcat.py](scripts/analyze_mifitness_logcat.py), [scripts/parse_bluetooth_dumpsys.py](scripts/parse_bluetooth_dumpsys.py)
