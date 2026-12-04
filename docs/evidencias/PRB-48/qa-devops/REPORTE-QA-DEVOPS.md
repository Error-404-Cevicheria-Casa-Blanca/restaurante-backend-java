# Reporte QA & DevOps — Q03, Q05, Q07 y Q08 (2026-11-30)

- **Responsable:** Julio Alexander Pérez Muñoz (QA & DevOps Lead)
- **Rama de trabajo:** `docs/PRB-72-46-ajustes-seguimiento` (evidencias ejecutadas en PR #17 / `feature/PRB-72-46-qa-devops-evidencias`)
- **Entorno ejecutado:** Windows + PowerShell 7 + PostgreSQL `17.12` (`localhost:5432`) + Backend Java `0.2.0` (`localhost:8080`) + Django `5.2.18` (worker `despachar_impresion` en modo `DUMMY`)
- **Decisión técnica (Versión y PostgreSQL):** Aunque el handoff inicial mencionaba `v0.1.0` y PostgreSQL 16, el equipo definió **`v2.0.0-prod`** como versión oficial de Go-Live y validó la compatibilidad y las evidencias sobre **PostgreSQL 17.12** (instalado en el entorno Windows de producción/QA).

---

## 1. Resumen por Tarea (`04-JULIO-AGENTE.md`)

| Código | Alcance | Estado | Evidencia Cruda |
|---|---|---|---|
| **Q03** | Release / Rollback (`restore-casablanca.ps1` + `rollback-release.ps1` + healthcheck + `psql`) | **PARCIALMENTE VERIFICADO** (Backend + PostgreSQL OK; APK tablet `NO VERIFICADO`) | `docs/evidencias/PRB-72/00b-backup-pre-rollback.txt`, `01-rollback.txt`, `02-restore.txt`, `03-health.txt`, `04-apk-rollback.txt`, `05-db-check.txt`, `CIERRE.md` |
| **Q04** | UAT matriz `PRB-46` (repetir tras merge de **D1** y **H5**) | **PENDIENTE / NO VERIFICADO** (bloqueado hasta que **D1** y **H5** estén mergeados en `develop`) | Referencia: `PRB-46/e2e-postgres-20261130/CIERRE.md` |
| **Q05** | Carga con Locust (`20` usuarios, rampa `5/s`, `30s`) contra `/api/v1/mesas` y `/api/v1/pedidos` | **CUMPLE** (cierre consola `q05-01`: `648` reqs, `0` fallos, `p95 = 57 ms < 300 ms`; `0` duplicados en PostgreSQL) | `docs/evidencias/PRB-48/qa-devops/q05-01-locust-run.txt` (cierre final), `q05-02-locust_stats.csv` (snapshot intermedio), `q05-02-locust_failures.csv`, `q05-02-locust_stats_history.csv`, `q05-04-db-idempotencia.txt` |
| **Q07** | Backup PostgreSQL, healthcheck worker Django (`--healthcheck`) y rotación de logs | **CUMPLE** | `docs/evidencias/PRB-48/qa-devops/q07-01-backup-postgres.txt`, `q07-02-worker-loop-y-rotacion.txt`, `q07-03-worker-healthcheck.txt` |
| **Q08** | Publicación de métricas y enlace de evidencias | **CUMPLE** | Este documento (`REPORTE-QA-DEVOPS.md`) y `docs/evidencias/PRB-72/CIERRE.md` |

---

## 2. Q03 — Release y Simulacro de Rollback (`PRB-72`)

- **Dump base (15:22:55):** `C:\CasaBlanca\backups\db\casablanca_20261130_152255.dump` (`59049` bytes, `SHA-256: FE88495AE0B1FAF79ECE69C1DF9585DCD033F437680F12A05B0DC00FA8CABB84`), datos registrados en `docs/evidencias/PRB-48/qa-devops/q07-01-backup-postgres.txt` (mientras que `docs/evidencias/PRB-72/00b-backup-pre-rollback.txt` contiene el código de salida `EXIT=0`).
- **Restore aislado (`02-restore.txt` y `05-db-check.txt`):** ejecutado `scripts/backup/restore-casablanca.ps1` hacia `casablanca_rollback_test` (`mesa=13`, `usuario=5`, `producto=5`, `terminal=2`, `turno=2`, `pedido=0`, `pago=0`, `EXIT=0`).
- **Rollback completo (`01-rollback.txt` y `03-health.txt`):** ejecutado `scripts/deploy/rollback-release.ps1` restaurando `.jar` previo (`C:\CasaBlanca\releases\restaurante-backend-v2.0.0-prev.jar`) y BD `casablanca` (`EXIT=0`). Al no existir servicio Windows registrado en este entorno sin elevación, el `.jar` restaurado se arrancó directamente y se verificó `GET /api/v1/health` (`HTTP 200`, `{"status":"UP","db":"UP","version":"0.2.0"}`) y `GET /api/v1/version` (`EXIT=0`).
- **APK en tablet (`04-apk-rollback.txt`):** **NO VERIFICADO** (`adb devices -l` sin dispositivo físico conectado por USB).

---

## 3. Q07 — Backups, Healthcheck del Worker y Rotación de Logs

1. **Backup PostgreSQL (`q07-01-backup-postgres.txt`):**
   - Ejecución de `scripts/backup/backup-casablanca.ps1` sobre `casablanca` → `casablanca_20261130_153054.dump` (`59097` bytes, SHA-256 `4EE4F681A8B48E6BBA59567171D0754DD090899CD54AFA762D641A5B596297DA`, `EXIT=0`).
2. **Rotación de logs del worker (`q07-02-worker-loop-y-rotacion.txt`):**
   - Ejecución de `manage.py despachar_impresion --loop --max-ciclos 4 --intervalo 0.5 --modo DUMMY --log-file logs/impresion/worker-q07.log --log-max-bytes 200 --log-backups 3 --health-file logs/impresion/health-q07.json` (`EXIT=0`).
   - Rotación real observada en disco: `worker-q07.log` (`112` bytes) y `worker-q07.log.1` (`133` bytes).
3. **Healthcheck del worker (`q07-03-worker-healthcheck.txt`):**
   - `manage.py despachar_impresion --healthcheck --health-file logs/impresion/health-q07.json --max-age-seconds 30` → `HEALTHY | pid=13572 | modo=DUMMY | ciclos=4 | edad=1.2s | pendientes=0` (`EXIT=0`).
   - `scripts/impresion/healthcheck_worker_impresion.ps1` → `HEALTHY | pid=13572 | modo=DUMMY | ciclos=4 | edad=2.3s | pendientes=0` (`EXIT=0`).

---

## 4. Q05 — Pruebas de Carga con Locust (`20` usuarios, `30s`)

Ejecutado con `scripts/loadtest/locustfile_produccion_lan.py` (actualizado al contrato vigente `usuario`/`clave`/`terminal_codigo` y `CrearPedidoRequest`) contra `http://localhost:8080` + PostgreSQL `17.12`. Los valores finales de la tabla (`648` reqs, `202/138/97/97`, `p95 = 57 ms`) provienen del resumen de cierre en consola (`q05-01-locust-run.txt`); el archivo `q05-02-locust_stats.csv` (`644` reqs, `201/137/96/96`, `p95 = 56 ms`) corresponde a un snapshot/corte intermedio generado instantes antes del cierre final:

| Endpoint | Reqs | Fallos | Mediana (ms) | p95 (ms) | p99 (ms) | SLA `< 300 ms` (p95) |
|---|---:|---:|---:|---:|---:|---|
| `GET /api/v1/health` | 94 | 0 (0.0%) | 4 | 7 | 9 | CUMPLE |
| `GET /api/v1/mesas` | 202 | 0 (0.0%) | 8 | 17 | 81 | CUMPLE |
| `GET /api/v1/pedidos?estado=PENDIENTE` | 138 | 0 (0.0%) | 31 | 50 | 310 | CUMPLE |
| `POST /api/v1/pedidos (1st - 201)` | 97 | 0 (0.0%) | 26 | 57 | 590 | CUMPLE |
| `POST /api/v1/pedidos (Retry Idempotente - 200)` | 97 | 0 (0.0%) | 10 | 28 | 56 | CUMPLE |
| `POST /api/v1/auth/login` | 20 | 0 (0.0%) | 320 | 1100 | 1100 | Esperado (BCrypt rampa inicial) |
| **Agregado** | **648** | **0 (0.0%)** | **11** | **57** | **360** | **CUMPLE (`57 ms < 300 ms`)** |

- **Verificación de idempotencia en PostgreSQL (`q05-04-db-idempotencia.txt`):** `total_pedidos = 97`, `request_ids_unicos = 97`, **`duplicados = 0`**, y `97` trabajos `COMANDA` en estado `PENDIENTE` en `impresion_cola` (`EXIT=0`).
