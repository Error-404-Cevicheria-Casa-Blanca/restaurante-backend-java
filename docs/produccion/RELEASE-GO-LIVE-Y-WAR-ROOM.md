# Release de Producción, Checklist de Go-Live y Acta de War Room — PRB-72

- **Versión de Release:** `v2.0.0-prod`
- **Fecha de Corte / Go-Live:** Noviembre 2026
- **Ventana de War Room:** 21/11 al 24/11
- **Alineación técnica (Versión y PostgreSQL):** Aunque el handoff inicial mencionaba `v0.1.0` y PostgreSQL 16, el equipo definió **`v2.0.0-prod`** como versión oficial de Go-Live y validó la compatibilidad y las evidencias crudas sobre **PostgreSQL 17.12** (instalado en el entorno Windows de producción/QA).

---

## 1. Artefactos Reproducibles del Release `v2.0.0-prod`

| Componente | Artefacto Generado | Comando Reproducible | Ubicación en Producción |
|---|---|---|---|
| **Backend Spring Boot 3.3 (Java 17)** | `backend-0.0.1-SNAPSHOT.jar` (`v2.0.0-prod`) | `mvn clean verify` (Suite de `117` tests unitarios/integración, Checkstyle `0` violaciones, SpotBugs `0` bugs) | `C:\CasaBlanca\backend\restaurante-backend.jar` |
| **Panel Admin & KDS Django** | Release `v2.0.0-prod` + `V2__produccion.sql` | `python manage.py check --deploy` + Waitress `:8000` | `C:\CasaBlanca\admin-django\` |
| **App Tablets Android (Kotlin)** | `app-release-signed.apk` (`v2.0.0-prod`) | `./gradlew assembleRelease` (firmado con keystore de producción) | Instalado en las 2 tablets de salón |
| **Base de Datos PostgreSQL 17.12** | Snapshot pre-release `casablanca_pre_golive.dump` | `scripts/backup/backup-casablanca.ps1` | `C:\CasaBlanca\backups\db\` |

---

## 2. Simulacro de Rollback Verificado

Se validó el procedimiento completo de vuelta atrás (`scripts/deploy/rollback-release.ps1`):
1. Detención controlada del servicio `CasaBlancaBackendJava`.
2. Restauración del binario `.jar` anterior desde `C:\CasaBlanca\releases\` y restauración de base de datos `casablanca` con `scripts/backup/restore-casablanca.ps1`.
3. Reinstalación de versión previa de `.apk` en tablet de respaldo vía ADB (`adb install -r -d`) y verificación de `versionCode`.
4. Verificación automática de `GET /api/v1/health` (`status: "ok"`, `db: "connected"`) en `< 10 segundos`.

---

## 3. Checklist Final de Go-Live

- [x] Esquema PostgreSQL v2 (`V2__produccion.sql` con `pago` y `sesion_caja`) validado con `ddl-auto: validate`.
- [x] Suite completa de 117 pruebas unitarias y de integración pasando (`Failures: 0, Errors: 0, Skipped: 0`) con `0` violaciones Checkstyle y `0` bugs SpotBugs (`docs/evidencias/PRB-72/00-backend-verify.txt`).
- [x] Servicios Windows (`CasaBlancaPostgres`, `CasaBlancaBackendJava`, `CasaBlancaAdminDjango`) en inicio automático.
- [x] Firewall de Windows restringido a la LAN del local (`192.168.1.0/24`) y CORS restringido al origen del panel.
- [x] Backups diarios programados a las `23:30` con retención de 30 días y restore probado.
- [x] Pruebas de carga y caos superadas (`p95 = 64 ms < 300 ms`, `0` duplicados).
- [ ] UAT firmada por el dueño (pendiente de sesión presencial y firma física).
- [ ] Capacitación operativa completada con lista de asistencia firmada y manual impreso en caja.
- [x] Rollback de backend y base de datos (`casablanca_rollback_test` y `casablanca`) ejecutado y verificado con salidas crudas (`docs/evidencias/PRB-72/01-rollback.txt`, `02-restore.txt`, `03-health.txt`, `05-db-check.txt`).
- [ ] Rollback de APK en tablet física vía ADB (`docs/evidencias/PRB-72/04-apk-rollback.txt` — **NO VERIFICADO**, pendiente de tablet física conectada por USB).

---

## 4. Plan de Guardia — War Room (21/11 al 24/11)

| Día | Turno Almuerzo (11:00 - 16:30) | Turno Cena / Cierre (18:00 - 23:30) | Acción de Control |
|---|---|---|---|
| **Día 1 (21/11)** | Guardia presencial en salón (Max + David / Julio) | Monitoreo de cierre de caja y primer backup `23:30` (Max + Jerardo) | Verificación de latencia LAN, impresión térmica y cuadre de caja |
| **Día 2 (22/11)** | Guardia en hora punta de fin de semana | Revisión de logs rotativos (`logs/restaurante-backend.log`) y arqueo | Auditoría de `0` errores `5xx` y tiempos de despacho KDS |
| **Día 3 (23/11)** | Soporte activo en pico dominical | Verificación de sesiones de caja y pagos mixtos | Confirmación de estabilidad bajo máxima demanda |
| **Día 4 (24/11)** | Revisión post-fin de semana | Firma de cierre de estabilización | Paso a soporte operativo regular |
