# Evidencia de Cierre — PRB-72: [P-26] Release Cloud con APK firmado y rollback

- **Issue Jira:** `PRB-72`
- **Responsable:** Julio Alexander Pérez Muñoz
- **Rama:** `fix/PRB-72-evidencias-vc3-y-uat` (commit de documentación aplicado sobre el commit de código **`f2a7bfa`** en `develop`; **el VPS continúa corriendo `f2a7bfa` sin requerir rebuild del contenedor**)
- **Estado:** PARCIALMENTE VERIFICADO (Backend `124` tests, evidencias Android `vc3/2.1.0` `05`–`09` y rollback local PostgreSQL 17.12 verificados `[x]`; `PRB-114` y `PRB-118` cerrados en `Listo` por Max; restore en VPS cloud, Locust cloud, downgrade APK `vc3 → vc2`, UAT `PRB-70` y capacitación `PRB-71` permanecen pendientes / `NO VERIFICADO`)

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
   - Configuración común: `BASE_URL = "https://casablanca-expo.duckdns.org/"`, `USE_FAKE_DATA = false`, `minSdk = 26`, `targetSdk = 37`, `base-config` con `cleartextTrafficPermitted=false` (HTTPS obligatorio para cloud), firmados con keystore de prueba `prb95-e2e.jks` (`CN=PRB-95 E2E, OU=Error404, O=La Casa Blanca, L=Cajamarca, ST=Cajamarca, C=PE`, RSA 2048, APK Signature Scheme v2, Cert SHA-256 `39fcf0faa330bda113375eb08214c1e3e192d735e5e834d74bb4671225e216d7`, fuera de Git).
   - **`TERM-01`:** `app-release-TERM01.apk` — SHA-256: `D09ADD54B63F683163625AFBAB41E7DA680235DDD21E1F5861F162C4339E88DB`
   - **`TERM-02`:** `app-release-TERM02.apk` — SHA-256: `9CB64D6E0A8F15DD2AA724054FB74C935C226A28ACBD829ECC9EACF7CE5D5A91`

> **Centralización de evidencias Android `vc3` (`05`–`09`) y estado en Kotlin:**
> - Las evidencias `05`–`09` que permanecen en `restaurante-app-kotlin` son **históricas del `vc2/2.0.0`**.
> - Las **evidencias vigentes del `vc3/2.1.0` están centralizadas aquí en `restaurante-backend-java/docs/evidencias/PRB-72/`** (repositorio maestro de documentación de cierre) para **no alterar `restaurante-app-kotlin` y mantener limpio e intacto su tag `v2.1.0-cloud` en `5a3ca5c`**.
> - El commit de documentación de este PR (`docs`) se aplica sobre el commit de código **`f2a7bfa`** en `develop`; **el VPS continúa corriendo `f2a7bfa` sin requerir rebuild del contenedor**. Los archivos `.apk` nunca se versionan en Git y `05-db-check.txt` se conserva intacto como evidencia de base de datos.

---

## 2. Evidencias Técnicas del APK Cloud `vc3/2.1.0` (`05`–`09`, Verificadas)

> **Herramientas Android SDK empleadas (`build-tools 36.0.0`):** `aapt.exe` (`Android Asset Packaging Tool, v0.2-13193326`), `aapt2.exe` (`Android Asset Packaging Tool (aapt) 2.20-13193326`), `apksigner.bat` y `dexdump.exe` desde `D:\android2\sdk\build-tools\36.0.0`. Todas las salidas de `05`, `08` y `09` se capturaron en formato crudo literal vía `2>&1 | Out-File -Encoding utf8` sin encabezados manuales ni parsers externos.

- [x] `docs/evidencias/PRB-72/05-buildconfig-release.txt`: salida cruda literal de `Get-FileHash -Algorithm SHA256` sobre `app-release-TERM01.apk` y `app-release-TERM02.apk` + `dexdump.exe -d classes2.dex` filtrando `Lcom/lacasablanca/mesero/BuildConfig;` (`2>&1 | Out-File -Encoding utf8`), confirmando ambos SHA-256 exactos, `APPLICATION_ID="com.lacasablanca.mesero"`, `BASE_URL="https://casablanca-expo.duckdns.org/"`, `BUILD_TYPE="release"`, `DEBUG=false`, `USE_FAKE_DATA=false`, `TERMINAL_CODIGO="TERM-01"` / `"TERM-02"`, `VERSION_CODE=3` y `VERSION_NAME="2.1.0"` (`EXIT=0/0`).
- [x] `docs/evidencias/PRB-72/06-apksigner.txt`: salida cruda de `apksigner verify --print-certs --verbose` sobre ambos APKs `vc3`, verificando firma v2 (`Verifies`, `RSA 2048`), `CN=PRB-95 E2E, OU=Error404, O=La Casa Blanca, L=Cajamarca, ST=Cajamarca, C=PE` y digests SHA-256/SHA-1/MD5 idénticos (`EXIT=0`).
- [x] `docs/evidencias/PRB-72/07-aapt-badging.txt`: salida cruda de `aapt2 dump badging` sobre ambos APKs `vc3`, confirmando `package: name='com.lacasablanca.mesero' versionCode='3' versionName='2.1.0'`, `minSdkVersion:'26'`, `targetSdkVersion:'37'` (`EXIT=0`).
- [x] `docs/evidencias/PRB-72/08-manifest-release.txt`: salida cruda literal de `aapt.exe dump xmltree <APK> AndroidManifest.xml` (`build-tools 36.0.0`, `2>&1 | Out-File -Encoding utf8`) sobre ambos APKs `vc3`, en formato nativo (`N:`, `E:`, `A:`, `(type 0x10)0x3`, `versionName="2.1.0"`, `minSdkVersion=(type 0x10)0x1a` [26], `targetSdkVersion=(type 0x10)0x25` [37], `networkSecurityConfig=@0x7f140007`, `EXIT=0/0`).
- [x] `docs/evidencias/PRB-72/09-network-security-config.txt`: salida cruda literal de `aapt.exe dump xmltree <APK> res/8G.xml` (`build-tools 36.0.0`, `2>&1 | Out-File -Encoding utf8`) sobre ambos APKs `vc3`, en formato nativo (`cleartextTrafficPermitted=(type 0x12)0x0`, `C: "192.168.1.10"`, `EXIT=0/0`). Confirma `base-config` con `cleartextTrafficPermitted=(type 0x12)0x0` y certificados del sistema (HTTPS obligatorio para `https://casablanca-expo.duckdns.org/`). *Nota transparente:* el recurso `res/8G.xml` empaquetado en `5a3ca5c` conserva el `domain-config` heredado de LAN local (`192.168.1.10`, `includeSubdomains=(type 0x12)0x0`) para compatibilidad post-expo, sin afectar el tráfico HTTPS cloud ni existir en `BuildConfig` / `classes*.dex`.

---

## 3. Evidencias de Verificación de Backend (Verificadas)
- [x] `docs/evidencias/PRB-72/01-backend-verify-cloud.txt`: `mvn clean verify` tras PR #20 (**`124/124` pruebas pasando**, `Failures: 0, Errors: 0, Skipped: 0`, SpotBugs `0` bugs, `BUILD SUCCESS`, `EXIT=0`).
- [x] `docs/evidencias/PRB-72/00-backend-verify.txt`: corrida histórica previa (`117/117` pruebas pasando, conservada intacta).

---

## 4. Salidas Crudas de Rollback (PostgreSQL 17.12 / Cloud / APK)
- [x] **Rollback de backend y base de datos en Windows / PostgreSQL 17.12:** completado y verificado con salidas crudas:
  - `docs/evidencias/PRB-72/00b-backup-pre-rollback.txt`: registra el código de salida `EXIT=0` del backup pre-rollback de las `15:22:55`; el detalle completo (`59049` bytes y `SHA-256: FE88495AE0B1FAF79ECE69C1DF9585DCD033F437680F12A05B0DC00FA8CABB84`) está registrado en `docs/evidencias/PRB-48/qa-devops/q07-01-backup-postgres.txt`.
  - `docs/evidencias/PRB-72/01-rollback.txt`: ejecución de `rollback-release.ps1` restaurando `.jar` previo y BD `casablanca` (`EXIT=0`).
  - `docs/evidencias/PRB-72/02-restore.txt`: ejecución de `restore-casablanca.ps1` sobre `casablanca_rollback_test` (`mesa=13`, `usuario=5`, `producto=5`, `pedido=0`, `pago=0`, `EXIT=0`).
  - `docs/evidencias/PRB-72/03-health.txt`: verificación de `GET /api/v1/health` (`{"status":"UP","db":"UP","version":"0.2.0"}`, HTTP `200`) y `GET /api/v1/version` (`EXIT=0`).
  - `docs/evidencias/PRB-72/05-db-check.txt`: verificación `psql` de 7 tablas en `casablanca_rollback_test` (`mesa=13`, `usuario=5`, `producto=5`, `terminal=2`, `turno=2`, `pedido=0`, `pago=0`, `EXIT=0`).
- [ ] **Restore en VPS cloud (`casablanca_restore_test`) y health antes/después (`https://casablanca-expo.duckdns.org/health`):** pendiente de adjuntar evidencia del VPS.
- [ ] **Downgrade de APK `vc3 → vc2` (`docs/evidencias/PRB-72/04-apk-rollback.txt`):** **`NO VERIFICADO`** (condicionado a disponer de un `vc2` firmado con `prb95-e2e.jks`; el `vc2` previo estaba firmado con otro certificado `CN=Cevicheria La Casa Blanca` y produce `INSTALL_FAILED_UPDATE_INCOMPATIBLE`).
