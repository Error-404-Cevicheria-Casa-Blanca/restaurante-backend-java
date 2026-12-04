# Evidencia de Cierre — PRB-72: [P-26] Release Cloud con APK firmado y rollback

- **Issue Jira:** `PRB-72`
- **Responsable:** Julio Alexander Pérez Muñoz
- **Rama:** `docs/PRB-70-71-72-cierre-cloud` (actualización cloud sobre `develop` tras PR #20)
- **Estado:** PARCIALMENTE VERIFICADO (Backend `124` tests y rollback local PostgreSQL 17.12 verificados `[x]`; restore en VPS cloud, Locust cloud y downgrade APK `vc3 → vc2` pendientes `[ ]` / `NO VERIFICADO`)

> **Decisión técnica de alineación (Versión, `/version` y PostgreSQL):**
> - El tag `v2.0.0-prod` se mantiene intacto en los 3 repositorios; el release de exposición cloud adopta `v2.1.0-cloud` (borrador en `docs/produccion/RELEASE-NOTES-v2.1.0-cloud.md`) sobre **PostgreSQL 17.12 / `postgres:17`**.
> - El valor `"version": "0.2.0"` devuelto por `GET /api/v1/version` y `GET /api/v1/health` corresponde a la versión interna del artefacto en `HealthController.java`, independiente del tag Git de release.
> - La suite Java actual tras PR #20 cuenta con **`124` pruebas** (`docs/evidencias/PRB-72/01-backend-verify-cloud.txt`, `Failures: 0, Errors: 0, Skipped: 0`, Checkstyle `0`, SpotBugs `0`, `EXIT=0`).
> - La carga **Locust LAN Q05** (servidor local, NO cloud) registró **`p95 = 57 ms`** (`q05-01-locust-run.txt`, `648` reqs, `0` fallos, `30 s`, `20` usuarios, `0` duplicados).

---

## 1. Artefactos Cloud (`v2.1.0-cloud`)

1. **Documento de Release, Runbook de Rollback y Release Notes:**
   - `docs/produccion/RELEASE-GO-LIVE-Y-WAR-ROOM.md`
   - `docs/produccion/RELEASE-NOTES-v2.1.0-cloud.md`
2. **APKs Android Release Cloud (`restaurante-app-kotlin`, `versionCode=3`, `versionName=2.1.0`):**
   - Configuración común: `BASE_URL = "https://casablanca-expo.duckdns.org/"`, `USE_FAKE_DATA = false`, `minSdk = 26`, `targetSdk = 37`, sin cleartext, firmados con keystore de prueba `prb95-e2e.jks` (`CN=PRB-95 E2E`, fuera de Git).
   - **`TERM-01`:** `app-release-TERM01.apk` — SHA-256: `D09ADD54B63F683163625AFBAB41E7DA680235DDD21E1F5861F162C4339E88DB`
   - **`TERM-02`:** `app-release-TERM02.apk` — SHA-256: `9CB64D6E0A8F15DD2AA724054FB74C935C226A28ACBD829ECC9EACF7CE5D5A91`

---

## 2. Evidencias de Verificación de Backend (Verificadas)
- [x] `docs/evidencias/PRB-72/01-backend-verify-cloud.txt`: `mvn clean verify` tras PR #20 (**`124/124` pruebas pasando**, `Failures: 0, Errors: 0, Skipped: 0`, SpotBugs `0` bugs, `BUILD SUCCESS`, `EXIT=0`).
- [x] `docs/evidencias/PRB-72/00-backend-verify.txt`: corrida histórica previa (`117/117` pruebas pasando, conservada intacta).

---

## 3. Salidas Crudas de Rollback (PostgreSQL 17.12 / Cloud / APK)
- [x] **Rollback de backend y base de datos en Windows / PostgreSQL 17.12:** completado y verificado con salidas crudas:
  - `docs/evidencias/PRB-72/00b-backup-pre-rollback.txt`: registra el código de salida `EXIT=0` del backup pre-rollback de las `15:22:55`; el detalle completo (`59049` bytes y `SHA-256: FE88495AE0B1FAF79ECE69C1DF9585DCD033F437680F12A05B0DC00FA8CABB84`) está registrado en `docs/evidencias/PRB-48/qa-devops/q07-01-backup-postgres.txt`.
  - `docs/evidencias/PRB-72/01-rollback.txt`: ejecución de `rollback-release.ps1` restaurando `.jar` previo y BD `casablanca` (`EXIT=0`).
  - `docs/evidencias/PRB-72/02-restore.txt`: ejecución de `restore-casablanca.ps1` sobre `casablanca_rollback_test` (`mesa=13`, `usuario=5`, `producto=5`, `pedido=0`, `pago=0`, `EXIT=0`).
  - `docs/evidencias/PRB-72/03-health.txt`: verificación de `GET /api/v1/health` (`{"status":"UP","db":"UP","version":"0.2.0"}`, HTTP `200`) y `GET /api/v1/version` (`EXIT=0`).
  - `docs/evidencias/PRB-72/05-db-check.txt`: verificación `psql` de 7 tablas en `casablanca_rollback_test` (`mesa=13`, `usuario=5`, `producto=5`, `terminal=2`, `turno=2`, `pedido=0`, `pago=0`, `EXIT=0`).
- [ ] **Restore en VPS cloud (`casablanca_restore_test`) y health antes/después (`https://casablanca-expo.duckdns.org/health`):** pendiente de adjuntar evidencia del VPS.
- [ ] **Downgrade de APK `vc3 → vc2` (`docs/evidencias/PRB-72/04-apk-rollback.txt`):** **`NO VERIFICADO`** (condicionado a disponer de un `vc2` firmado con `prb95-e2e.jks`; el `vc2` previo estaba firmado con otro certificado `CN=Cevicheria La Casa Blanca` y produce `INSTALL_FAILED_UPDATE_INCOMPATIBLE`).
