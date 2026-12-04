# Evidencia de Cierre — PRB-72: [P-26] Release de producción con APK firmado y rollback

- **Issue Jira:** `PRB-72`
- **Responsable:** Julio Alexander Pérez Muñoz
- **Rama:** `docs/PRB-70-71-72-cierre-cloud` (actualización cloud sobre `develop`)
- **Estado:** PARCIALMENTE VERIFICADO (Rollback de backend y PostgreSQL 17.12 verificado `[x]`; rollback cloud en VPS y downgrade APK `vc3 → vc2` en celular físico pendientes `[ ]` / `NO VERIFICADO`)

> **Decisión técnica de alineación (Versión, `/version` y PostgreSQL):**
> - El tag `v2.0.0-prod` se mantiene intacto en los 3 repositorios; el release de exposición cloud adopta `v2.1.0-cloud` (borrador en `docs/produccion/RELEASE-NOTES-v2.1.0-cloud.md`) sobre **PostgreSQL 17.12 / `postgres:17`**.
> - El valor `"version": "0.2.0"` devuelto por `GET /api/v1/version` y `GET /api/v1/health` corresponde a la versión interna del artefacto en `HealthController.java`, independiente del tag Git de release.
> - La suite Java cuenta con **`125` pruebas** tras PR #20 (`117` en la evidencia inicial `00-backend-verify.txt`) y la carga Q05 registró **`p95 = 57 ms`** (`q05-01-locust-run.txt`, `648` reqs, `0` fallos, `0` duplicados).

---

## 1. Resumen de Entregables Técnicos

1. **Documento de Release, Checklist de Go-Live y Acta de War Room (`docs/produccion/RELEASE-GO-LIVE-Y-WAR-ROOM.md`):**
   - Especificación de artefactos reproducibles (`v2.0.0-prod`: `.jar`, `.apk`, `.dump`).
   - Procedimiento de rollback parametrizado (`scripts/deploy/rollback-release.ps1` hacia base de datos `casablanca` y reinstalación de APK previo vía ADB).
2. **Configuración de Red Segura y Build Android (`restaurante-app-kotlin`):**
   - `network_security_config.xml` configurado para restringir cleartext traffic exclusivamente hacia `192.168.1.10`.
   - `build.gradle.kts` actualizado con `versionCode = 2`, `versionName = "2.0.0"` y `baseUrlRelease = "http://192.168.1.10:8080/"`.
   - Certificado de firma de producción (fuera de Git): `CN=Cevicheria La Casa Blanca, OU=Equipo Error 404, O=La Casa Blanca, L=Cajamarca, ST=Cajamarca, C=PE` (RSA 2048 bits), huella SHA-256: `26f29213c2662103c04a324e50c7cbfba37d692077473f1ce04bde589f37a4ff`.

## 2. Evidencias de Compilación y Verificación de APK (Verificadas)
- [x] `docs/evidencias/PRB-72/00-backend-verify.txt`: `mvn clean verify` (`117/117` pruebas pasando, Checkstyle `0` violaciones, SpotBugs `0` bugs).
- [x] `docs/evidencias/PRB-72/05-buildconfig-release.txt`: `BuildConfig.java` de release (`VERSION_CODE = 2`, `VERSION_NAME = "2.0.0"`, `BASE_URL = "http://192.168.1.10:8080/"`, `USE_FAKE_DATA = false`, `BYPASS_TUNNEL = false`).
- [x] `docs/evidencias/PRB-72/06-apksigner.txt`: Verificación de firma v2 con certificado de producción (`apksigner verify --verbose --print-certs`).
- [x] `docs/evidencias/PRB-72/07-aapt-badging.txt`: Metadatos del APK (`versionCode='2'`, `versionName='2.0.0'`).
- [x] `docs/evidencias/PRB-72/08-manifest-release.txt`: Manifiesto compilado con `android:networkSecurityConfig` y sin `usesCleartextTraffic="true"`.
- [x] `docs/evidencias/PRB-72/09-network-security-config.txt`: XML compilado (`res/8G.xml` / `xml/network_security_config`) con `base-config cleartextTrafficPermitted="false"` y `domain-config` exclusivo para `192.168.1.10`.

## 3. Salidas Crudas de Rollback (Entorno Windows / PostgreSQL 17.12)
- [x] **Rollback de backend y base de datos:** completado y verificado con salidas crudas:
  - `docs/evidencias/PRB-72/00b-backup-pre-rollback.txt`: registra el código de salida `EXIT=0` del backup pre-rollback de las `15:22:55`; el detalle completo (`59049` bytes y `SHA-256: FE88495AE0B1FAF79ECE69C1DF9585DCD033F437680F12A05B0DC00FA8CABB84`) está registrado en `docs/evidencias/PRB-48/qa-devops/q07-01-backup-postgres.txt`.
  - `docs/evidencias/PRB-72/01-rollback.txt`: ejecución de `rollback-release.ps1` restaurando `.jar` previo y BD `casablanca` (`EXIT=0`; sin servicio Windows registrado en este entorno, el `.jar` restaurado se arrancó manualmente a continuación).
  - `docs/evidencias/PRB-72/02-restore.txt`: ejecución de `restore-casablanca.ps1` sobre `casablanca_rollback_test` (`mesa=13`, `usuario=5`, `producto=5`, `pedido=0`, `pago=0`, `EXIT=0`).
  - `docs/evidencias/PRB-72/03-health.txt`: verificación de `GET /api/v1/health` (`{"status":"UP","db":"UP","version":"0.2.0"}`, HTTP `200`) y `GET /api/v1/version` (`EXIT=0`).
  - `docs/evidencias/PRB-72/05-db-check.txt`: verificación `psql` de 7 tablas en `casablanca_rollback_test` (`mesa=13`, `usuario=5`, `producto=5`, `terminal=2`, `turno=2`, `pedido=0`, `pago=0`, `EXIT=0`).
- [ ] **Rollback de APK en tablet física (`docs/evidencias/PRB-72/04-apk-rollback.txt`):** **NO VERIFICADO** (`adb devices -l` sin dispositivo/tablet física conectada por USB para `adb install -r -d`).
