# Release de Producción Cloud, Runbook de Rollback y Checklist Go-Live — PRB-72

- **Tag base existente (intacto):** `v2.0.0-prod` (no reescribir)
- **Versión objetivo de exposición cloud:** `v2.1.0-cloud` (ver borrador en `docs/produccion/RELEASE-NOTES-v2.1.0-cloud.md`)
- **URL Pública HTTPS Cloud:** `https://casablanca-expo.duckdns.org/`
- **Alineación técnica (Versión, `/version` y PostgreSQL):**
  - Aunque el handoff inicial mencionaba `v0.1.0` y PostgreSQL 16, el equipo definió `v2.0.0-prod` / `v2.1.0-cloud` como versiones de release y validó todas las evidencias sobre **PostgreSQL 17.12** (y contenedor `postgres:17` en VPS).
  - **Aclaración `/api/v1/version`:** el campo `"version": "0.2.0"` que devuelve `GET /api/v1/version` y `GET /api/v1/health` corresponde a la versión interna del artefacto Java declarada en `HealthController.java`, independiente del tag Git de release (`v2.0.0-prod` / `v2.1.0-cloud`).

---

## 1. Artefactos Reproducibles del Release Cloud (`v2.1.0-cloud`)

| Componente | Artefacto / Rama | Verificación Reproducible | Despliegue Expo Cloud |
|---|---|---|---|
| **Backend Spring Boot (Java 17/21)** | `backend-0.0.1-SNAPSHOT.jar` (`/version`: `0.2.0`) | `.\mvnw.cmd clean verify` (`125` tests tras PR #20; `117` en evidencia inicial `00-backend-verify.txt`; Checkstyle `0`, SpotBugs `0`) | Contenedor `java` tras Caddy (`https://casablanca-expo.duckdns.org/api/v1/*`) |
| **Panel Admin, KDS & Worker Django** | `restaurante-admin-django` (`PRB-116`, `PRB-117`) | `flake8`, `manage.py check`, `pytest` (SQLite + PostgreSQL 17), `collectstatic` (`/static` 200) | Contenedores `django`, `worker` (`--modo NETWORK`) y `receptor` (TCP 9100) |
| **App Celulares Android (Kotlin)** | `app-release.apk` (`versionCode = 3`, `versionName = "2.1.0"`) | `.\gradlew.bat assembleRelease -PbaseUrl=https://casablanca-expo.duckdns.org/ -PuseFakeData=false` (firmado con keystore de producción fuera de Git) | Instalado en 2 celulares físicos (`TERM-01` / `TERM-02`) |
| **Base de Datos PostgreSQL 17** | Snapshot `backup-pre-release.dump` (`pg_dump -Fc`) | `docker compose exec -T db pg_dump ...` + `pg_restore` en `casablanca_restore_test` | Contenedor `db` (`postgres:17`, red Docker interna) |

---

## 2. Procedimiento Completo de Rollback Cloud (`vc3 → vc2` + BD Docker + Health)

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

### 2.2 Rollback de App Android (`versionCode = 3` → `versionCode = 2`) en Celular Físico
```powershell
# Reinstalar APK previo firmado con el mismo keystore (downgrade permitido con -d)
adb devices -l 2>&1 | Out-File -Encoding utf8 docs/evidencias/PRB-72/04-apk-rollback.txt
adb install -r -d .\releases\app-release-vc2.apk 2>&1 | Out-File -Encoding utf8 -Append docs/evidencias/PRB-72/04-apk-rollback.txt
adb shell dumpsys package com.lacasablanca.mesero | Select-String "versionCode|versionName" | Out-File -Encoding utf8 -Append docs/evidencias/PRB-72/04-apk-rollback.txt
```
*(Para entorno local Windows post-expo sigue vigente `scripts/deploy/rollback-release.ps1` + `scripts/backup/restore-casablanca.ps1`, ya probado en PostgreSQL 17.12.)*

---

## 3. Checklist Final de Go-Live / Exposición

- [x] Esquema PostgreSQL 17 validado con `ddl-auto: validate` (`schema.sql` + `seeds_produccion.sql`).
- [x] Suite Java en verde (`125` tests tras PR #20; `117` en `docs/evidencias/PRB-72/00-backend-verify.txt`; `0` Checkstyle, `0` SpotBugs).
- [x] Branch protection, required checks y auditoría de secretos en los 3 repos (`main` y `develop` protegidas).
- [x] Backups diarios (`pg_dump -Fc`) y restore aislado probados en PostgreSQL 17.12 (`02-restore.txt`, `05-db-check.txt`, `q07-01-backup-postgres.txt`).
- [x] Pruebas de carga Locust LAN superadas en Q05 (`648` reqs, `0` fallos, **`p95 = 57 ms < 300 ms`** en `q05-01-locust-run.txt`, `0` duplicados en `97/97` pedidos).
- [x] Rollback de backend y base de datos (`casablanca_rollback_test` y `casablanca`) verificado en Windows/PostgreSQL 17.12 (`01-rollback.txt`, `02-restore.txt`, `03-health.txt`, `05-db-check.txt`).
- [ ] Rollback de BD Docker en VPS cloud (`casablanca_restore_test`) y verificación `https://casablanca-expo.duckdns.org/health` antes/después.
- [ ] Rollback de APK (`vc3 → vc2`) en celular físico vía ADB (`docs/evidencias/PRB-72/04-apk-rollback.txt` — **NO VERIFICADO** hasta ejecutar `adb install -r -d`).
- [ ] Prueba de carga Locust contra cloud (`https://casablanca-expo.duckdns.org/`).
- [ ] UAT remota con dueño/mozo y acta firmada (`PRB-70`) + capacitación y lista de asistencia firmada (`PRB-71`).
- [ ] 3 PRs `develop → main` (Java, Django, Kotlin) y regularización de Sprints 6, 7 y 8 en Jira.

### Exclusiones Declaradas (`NO VERIFICADO` sin Hardware)
- **Impresora térmica física / corte de papel (`PRB-110`):** `NO VERIFICADO` (validado en software vía receptor virtual TCP 9100 `PRB-116`).
- **Tablet física (`layout-sw600dp` en `PRB-46`):** `NO VERIFICADO` (validado en 2 celulares Android físicos).

---

## 4. Plan de Guardia — War Room (Pre-Expo y Exposición)

| Fase | Guardia Principal | Acción de Control |
|---|---|---|
| **Ensayo General (Pre-Expo)** | Todo el equipo (Max, Jerardo, David, Julio) | Verificar `https://casablanca-expo.duckdns.org/health`, `/static`, 2 celulares (`TERM-01`/`TERM-02`), visor `<URL_VISOR_PRIVADA>`, backup/restore y respaldo offline |
| **Día de Exposición** | War Room activo (remoto/presencial) | Monitoreo de contenedores Docker/Caddy, `0` errores `5xx`, contingencia lista ante caída de Internet o fallo de celular |
