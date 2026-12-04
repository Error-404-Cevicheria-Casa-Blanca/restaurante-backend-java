# Release Notes (Borrador) — `v2.1.0-cloud` (Exposición Cloud HTTPS)

- **Estado del tag:** **BORRADOR** *(el tag `v2.0.0-prod` se mantiene intacto en los 3 repositorios; `v2.1.0-cloud` **ya existe en `restaurante-app-kotlin` (`5a3ca5c`) y no se recrea**; solo se creará en `restaurante-backend-java` y `restaurante-admin-django` desde `main` tras mergear `develop → main` con confirmación humana)*.
- **URL Pública Cloud HTTPS:** `https://casablanca-expo.duckdns.org/`
- **Responsable Release / QA:** Julio Alexander Pérez Muñoz

> **Seguridad:** Este documento no incluye contraseñas, PINs ni tokens privados. Las credenciales operativas (`<PASSWORD_PANEL>`, `<PIN_MOZO>`, `<URL_VISOR_PRIVADA>`) se gestionan exclusivamente por canal privado y archivo `.env` fuera de Git, y deben rotarse al finalizar la exposición.

---

## 1. Qué incluye `v2.1.0-cloud`

1. **Infraestructura Cloud HTTPS (`PRB-115` / `PRB-98`):**
   - Despliegue en VPS con Docker Compose (`postgres:17`, Spring Boot Java, Django Waitress, Worker de impresión, Receptor virtual ESC/POS 9100 y Caddy con HTTPS público Let's Encrypt).
   - Endpoints públicos tras Caddy: `https://casablanca-expo.duckdns.org/health`, `/version`, `/api/v1/*`, `/static/*` y panel administrativo/KDS.
2. **Backend Spring Boot (`restaurante-backend-java`):**
   - Suite actualizada a **`124` pruebas** tras PR #20 (`docs/evidencias/PRB-72/01-backend-verify-cloud.txt`, `Failures: 0, Errors: 0, Skipped: 0`, Checkstyle `0`, SpotBugs `0`, `EXIT=0`): H5/H6 sesiones multi-terminal, H10 división multi-pedido en mesa (`PRB-118` cerrado en `Listo` por Max junto con `PRB-114`), impresión en cola `impresion_cola`, pagos mixtos e idempotencia `client_request_id`.
   - *Nota técnica:* `GET /api/v1/version` reporta `"version": "0.2.0"` (versión interna definida en `HealthController.java`), distinta del tag Git de release (`v2.1.0-cloud`). El artefacto `backend-0.0.1-SNAPSHOT.jar` deberá versionarse sin `SNAPSHOT` en un release posterior.
   - Prueba de carga **Locust LAN Q05** (servidor local PostgreSQL 17.12, NO cloud): `648` requests, `0` fallos, `30 s`, `20` usuarios, **`p95 = 57 ms`** (`< 300 ms` RNF LAN), `0` duplicados en `97/97` pedidos. *(La prueba de carga contra `https://casablanca-expo.duckdns.org/` queda marcada como pendiente `[ ]`.)*
3. **Panel Django, KDS y Receptor Virtual (`restaurante-admin-django`):**
   - Fix P0 PostgreSQL (`D1`, `PR #18`), suite PostgreSQL 17 en CI (`H8`, `PR #19`), receptor virtual ESC/POS TCP 9100 + visor web (`PRB-116`) y `collectstatic` + proxy/CSRF cloud (`PRB-117`, `PR #20`).
4. **App Android (`restaurante-app-kotlin`):**
   - Resolución dinámica de imágenes y URL cloud desde Ajustes (`PRB-99`, `PR #49`).
   - Release cloud `versionCode = 3` (`versionName = "2.1.0"`, `PR #50`, `5a3ca5c`), 2 APKs firmados con `prb95-e2e.jks` (`CN=PRB-95 E2E`, fuera de Git):
     - `app-release-TERM01.apk` (SHA-256: `D09ADD54B63F683163625AFBAB41E7DA680235DDD21E1F5861F162C4339E88DB`)
     - `app-release-TERM02.apk` (SHA-256: `9CB64D6E0A8F15DD2AA724054FB74C935C226A28ACBD829ECC9EACF7CE5D5A91`)

---

## 2. Exclusiones y Pendientes Declarados (`NO VERIFICADO`)

- **Impresión física en papel y corte mecánico (`PRB-110`):** `NO VERIFICADO` (validado en red TCP 9100 y bytes ESC/POS con receptor virtual `PRB-116`).
- **Layout de tablet física (`layout-sw600dp` en `PRB-46`):** `NO VERIFICADO` (validado en 2 celulares Android físicos `TERM-01` / `TERM-02`).
- **Downgrade de APK `vc3 → vc2` (`04-apk-rollback.txt`):** `NO VERIFICADO` (condicionado a disponer de un `vc2` firmado con `prb95-e2e.jks`).
- **UAT remota (`PRB-70`) y Capacitación operativa (`PRB-71`):** `PENDIENTE DE EJECUCIÓN / NO VERIFICADO` (sin sesión ejecutada, sin lista de asistentes completada ni firma del dueño; ambos issues permanecen en `TEST` en Jira).

---

## 3. Referencia de Commits / Tags (`v2.0.0-prod` intacto y plan `v2.1.0-cloud`)

| Repositorio | Commit de `v2.0.0-prod` (`v2.0.0-prod^{commit}`) | Commit actual en `develop` | Plan de tag `v2.1.0-cloud` |
|---|---|---|---|
| `restaurante-backend-java` | `56ff34f` | `f2a7bfa` *(PR #21 mergeado; rama `fix/PRB-72-evidencias-vc3-y-uat` en curso)* | Crear desde `main` tras merge `develop → main` (con confirmación) |
| `restaurante-admin-django` | `f130400` | `c208fec` | Crear desde `main` tras merge `develop → main` (con confirmación) |
| `restaurante-app-kotlin` | `1fc05b7` *(tag anotado `24ba094`)* | `5a3ca5c` | **Ya existe en `5a3ca5c` — NO recrear** |

---

## 4. Riesgos Conocidos y Contactos de Soporte
- Dependencia de conectividad a Internet durante la exposición cloud (mitigación: capturas/video del ensayo y plan de contingencia en `MANUAL-OPERATIVO-2-PAGINAS.md`).
- Contactos War Room: Max (`max.munoz@tecsup.edu.pe`), Jerardo (`jerardo.cutipa@tecsup.edu.pe`), David (`david.rojas.g@tecsup.edu.pe`), Julio (`julio.perez.m@tecsup.edu.pe`).
