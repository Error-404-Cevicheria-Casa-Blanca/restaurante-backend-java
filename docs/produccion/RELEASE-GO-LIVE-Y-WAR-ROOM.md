# Release de Producción Cloud, Runbook de Rollback y Checklist Go-Live — PRB-72

- **Tag base existente (intacto):** `v2.0.0-prod` (no reescribir)
- **Versión objetivo de exposición cloud:** `v2.1.0-cloud` (ver borrador en `docs/produccion/RELEASE-NOTES-v2.1.0-cloud.md`)
- **URL Pública HTTPS Cloud:** `https://casablanca-expo.duckdns.org/`
- **Alineación técnica (Versión, `/version` y PostgreSQL):**
  - Aunque el handoff inicial mencionaba `v0.1.0` y PostgreSQL 16, el equipo definió `v2.0.0-prod` / `v2.1.0-cloud` como versiones de release y validó todas las evidencias sobre **PostgreSQL 17.12** (y contenedor `postgres:17` en VPS).
  - **Aclaración `/api/v1/version`:** el campo `"version": "0.2.0"` que devuelve `GET /api/v1/version` y `GET /api/v1/health` corresponde a la versión interna del artefacto Java declarada en `HealthController.java`, independiente del tag Git de release (`v2.0.0-prod` / `v2.1.0-cloud`).
  - **Deuda menor post-expo:** el artefacto `backend-0.0.1-SNAPSHOT.jar` deberá versionarse sin sufijo `SNAPSHOT` en un release posterior, y todas las credenciales entregadas para la exposición (`<PASSWORD_PANEL>`, `<PIN_MOZO>`, `<URL_VISOR_PRIVADA>`) deberán rotarse al finalizar.

---

## 1. Artefactos Reproducibles del Release Cloud (`v2.1.0-cloud`)

| Componente | Artefacto / Rama | Verificación Reproducible | Despliegue Expo Cloud |
|---|---|---|---|
| **Backend Spring Boot (Java 17/21)** | `backend-0.0.1-SNAPSHOT.jar` (`/version`: `0.2.0`) | `mvn clean verify` (`124` tests tras PR #20 en `docs/evidencias/PRB-72/01-backend-verify-cloud.txt`; `117` en evidencia histórica `00-backend-verify.txt`; Checkstyle `0`, SpotBugs `0`) | Contenedor `java` tras Caddy (`https://casablanca-expo.duckdns.org/api/v1/*`) |
| **Panel Admin, KDS & Worker Django** | `restaurante-admin-django` (`PRB-116`, `PRB-117`) | `flake8`, `manage.py check`, `pytest` (SQLite + PostgreSQL 17), `collectstatic` (`/static` 200) | Contenedores `django`, `worker` (`--modo NETWORK`) y `receptor` (TCP 9100) |
| **App Celulares Android (Kotlin)** | `app-release-TERM01.apk` y `app-release-TERM02.apk` (`versionCode=3`, `versionName=2.1.0`, `minSdk=26`, `targetSdk=37`) | `.\gradlew.bat assembleRelease -PbaseUrl=https://casablanca-expo.duckdns.org/ -PuseFakeData=false` (firmado con keystore de prueba `prb95-e2e.jks`, `CN=PRB-95 E2E`, no versionada) | Instalado en 2 celulares físicos (`TERM-01` / `TERM-02`) |
| **Base de Datos PostgreSQL 17** | Snapshot `backup-pre-release.dump` (`pg_dump -Fc`) | `docker compose exec -T db pg_dump ...` + `pg_restore` en `casablanca_restore_test` | Contenedor `db` (`postgres:17`, red Docker interna) |

---

## 2. Procedimiento Completo de Despliegue y Rollback Cloud

### 2.1 Rollback de Base de Datos en VPS (Docker Compose)
```bash
# 1) Health antes del rollback
curl -i https://casablanca-expo.duckdns.org/health > docs/evidencias/PRB-72/03-health-antes.txt

# 2) Dump pre-release y validación de listado
docker compose exec -T db pg_dump -U casablanca_app -d casablanca -Fc > backup-pre-release.dump
pg_restore --list backup-pre-release.dump | head

# 3) Restore aislado en base de prueba (NO sobrescribir producción en caliente sin validación)
docker compose exec -T db dropdb --if-exists -U casablanca_app casablanca_restore_test
docker compose exec -T db createdb -U casablanca_app casablanca_restore_test
docker compose exec -T db pg_restore -U casablanca_app -d casablanca_restore_test < backup-pre-release.dump
docker compose exec -T db psql -U casablanca_app -d casablanca_restore_test -c \
  "SELECT 'mesa' AS t, COUNT(*) FROM mesa UNION ALL SELECT 'usuario', COUNT(*) FROM usuario UNION ALL SELECT 'producto', COUNT(*) FROM producto;"

# 4) Health después del rollback
curl -i https://casablanca-expo.duckdns.org/health > docs/evidencias/PRB-72/03-health-despues.txt
```

### 2.2 Instalación de los 2 APKs Cloud (`vc3`) y Estado del Downgrade (`vc3 → vc2`)
Los 2 APKs cloud (`app-release-TERM01.apk` y `app-release-TERM02.apk`, `versionCode=3`, `versionName=2.1.0`, `BASE_URL=https://casablanca-expo.duckdns.org/`, `USE_FAKE_DATA=false`, `minSdk=26`, `targetSdk=37`) están firmados con la keystore de prueba `prb95-e2e.jks` (`CN=PRB-95 E2E`, no versionada).

**Por qué NO aplica `adb install -r -d` directo hacia el `vc2` del 09/11:** el APK `vc2` previo fue firmado con un certificado distinto (`CN=Cevicheria La Casa Blanca`), por lo que Android rechaza el downgrade in-place con `INSTALL_FAILED_UPDATE_INCOMPATIBLE`.

**Procedimiento real de instalación limpia en cada celular físico:**
```powershell
# 1) Desinstalar versión previa si el equipo tenía vc2 firmado con otro certificado
adb uninstall com.lacasablanca.mesero

# 2) Instalar el APK cloud correspondiente al terminal (TERM-01 o TERM-02)
adb install app-release-TERM01.apk
# (o: adb install app-release-TERM02.apk)

# 3) Verificar paquete y versión instalados
adb shell dumpsys package com.lacasablanca.mesero
```

**Estado del downgrade `vc3 → vc2` (`docs/evidencias/PRB-72/04-apk-rollback.txt`):** **`NO VERIFICADO`** (condicionado a disponer de un APK `vc2` compilado y firmado con la misma keystore `prb95-e2e.jks`).

*(Para entorno local Windows post-expo sigue vigente `scripts/deploy/rollback-release.ps1` + `scripts/backup/restore-casablanca.ps1`, ya probado en PostgreSQL 17.12.)*

---

## 3. Checklist Final de Go-Live / Exposición

- [x] Esquema PostgreSQL 17 validado con `ddl-auto: validate` (`schema.sql` + `seeds_produccion.sql`).
- [x] Suite Java en verde: **`124` pruebas** (`Failures: 0, Errors: 0, Skipped: 0`, `0` Checkstyle, `0` SpotBugs) tras PR #20 en `docs/evidencias/PRB-72/01-backend-verify-cloud.txt` (`117` en evidencia inicial `00-backend-verify.txt`).
- [x] Branch protection, required checks y auditoría de secretos en los 3 repos (`main` y `develop` protegidas).
- [x] Backups diarios (`pg_dump -Fc`) y restore aislado probados en PostgreSQL 17.12 (`02-restore.txt`, `05-db-check.txt`, `q07-01-backup-postgres.txt`).
- [x] Pruebas de carga **Locust LAN Q05** superadas en servidor local (`648` reqs, `0` fallos, **`p95 = 57 ms < 300 ms`**, `30 s`, `20` usuarios en `q05-01-locust-run.txt`, `0` duplicados en `97/97` pedidos) — *no corresponde a cloud*.
- [x] Rollback de backend y base de datos (`casablanca_rollback_test` y `casablanca`) verificado en Windows/PostgreSQL 17.12 (`01-rollback.txt`, `02-restore.txt`, `03-health.txt`, `05-db-check.txt`).
- [ ] Rollback de BD Docker en VPS cloud (`casablanca_restore_test`) y verificación `https://casablanca-expo.duckdns.org/health` antes/después.
- [ ] Downgrade de APK (`vc3 → vc2`) en celular físico (`docs/evidencias/PRB-72/04-apk-rollback.txt` — **`NO VERIFICADO`**, condicionado a disponer de un `vc2` firmado con `prb95-e2e.jks`).
- [ ] Prueba de carga Locust contra cloud (`https://casablanca-expo.duckdns.org/`).
- [ ] UAT remota (`PRB-70`) y capacitación operativa (`PRB-71`): **`PENDIENTE DE EJECUCIÓN / NO VERIFICADO`** (sin sesión ejecutada, sin asistentes registrados ni firma del dueño; ambos issues permanecen en `TEST` en Jira).
- [ ] Merge de los 3 PRs `develop → main` (Java `#22`, Django `#21`, Kotlin `#51` — abiertos y pendientes de aprobación/merge). *(Sprints 6, 7 y 8 regularizados en Jira; `PRB-114` y `PRB-118` ya cerrados en `Listo` por Max.)*

### Exclusiones y Pendientes Declarados (`NO VERIFICADO`)
- **Impresora térmica física / corte de papel (`PRB-110`):** `NO VERIFICADO` (validado en software vía receptor virtual TCP 9100 `PRB-116`).
- **Tablet física (`layout-sw600dp` en `PRB-46`):** `NO VERIFICADO` (validado en 2 celulares Android físicos).
- **UAT remota (`PRB-70`) y Capacitación operativa (`PRB-71`):** `PENDIENTE DE EJECUCIÓN / NO VERIFICADO` (sin sesión ejecutada ni firma del dueño).

---

## 4. Plan de Guardia — War Room (Pre-Expo y Exposición)

| Fase | Guardia Principal | Acción de Control |
|---|---|---|
| **Ensayo General (Pre-Expo)** | Todo el equipo (Max, Jerardo, David, Julio) | Verificar `https://casablanca-expo.duckdns.org/health`, `/static`, 2 celulares (`TERM-01`/`TERM-02`), visor `<URL_VISOR_PRIVADA>`, backup/restore y respaldo offline |
| **Día de Exposición** | War Room activo (remoto/presencial) | Monitoreo de contenedores Docker/Caddy, `0` errores `5xx`, contingencia lista ante caída de Internet o fallo de celular |
