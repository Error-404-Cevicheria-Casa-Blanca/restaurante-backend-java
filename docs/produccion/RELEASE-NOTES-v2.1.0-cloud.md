# Release Notes (Borrador) — `v2.1.0-cloud` (Exposición Cloud HTTPS)

- **Estado del tag:** **BORRADOR** *(el tag `v2.0.0-prod` se mantiene intacto en los 3 repositorios; `v2.1.0-cloud` ya existe en `restaurante-app-kotlin@5a3ca5c` y se creará en Java/Django únicamente tras confirmación humana y cierre de `develop → main`)*.
- **URL Pública Cloud HTTPS:** `https://casablanca-expo.duckdns.org/`
- **Responsable Release / QA:** Julio Alexander Pérez Muñoz

> **Seguridad:** Este documento no incluye contraseñas, PINs ni tokens privados. Las credenciales operativas (`<PASSWORD_PANEL>`, `<PIN_MOZO>`, `<URL_VISOR_PRIVADA>`) se gestionan exclusivamente por canal privado y archivo `.env` fuera de Git.

---

## 1. Qué incluye `v2.1.0-cloud`

1. **Infraestructura Cloud HTTPS (`PRB-115` / `PRB-98`):**
   - Despliegue en VPS con Docker Compose (`postgres:17`, Spring Boot Java, Django Waitress, Worker de impresión, Receptor virtual ESC/POS 9100 y Caddy con HTTPS público Let's Encrypt).
   - Endpoints públicos tras Caddy: `https://casablanca-expo.duckdns.org/health`, `/version`, `/api/v1/*`, `/static/*` y panel administrativo/KDS.
2. **Backend Spring Boot (`restaurante-backend-java`):**
   - Suite actualizada a **`125` pruebas** tras PR #20 (H5/H6 sesiones multi-terminal, H10 división de mesa, impresión en cola `impresion_cola`, pagos mixtos, idempotencia `client_request_id`).
   - *Nota técnica:* `GET /api/v1/version` reporta `"version": "0.2.0"` (versión interna definida en `HealthController.java`), distinta del tag Git de release (`v2.1.0-cloud`).
   - Prueba de carga Q05 en PostgreSQL 17.12: `648` requests, `0` fallos, **`p95 = 57 ms`** (`< 300 ms` RNF LAN), `0` duplicados en `97/97` pedidos.
3. **Panel Django, KDS y Receptor Virtual (`restaurante-admin-django`):**
   - Fix P0 PostgreSQL (`D1`, `PR #18`), suite PostgreSQL 17 en CI (`H8`, `PR #19`), receptor virtual ESC/POS TCP 9100 + visor web (`PRB-116`) y `collectstatic` + proxy/CSRF cloud (`PRB-117`, `PR #20`).
4. **App Android (`restaurante-app-kotlin`):**
   - Resolución dinámica de imágenes y URL cloud desde Ajustes (`PRB-99`, `PR #49`).
   - Bump a `versionCode = 3` (`versionName = "2.1.0"`, `PR #50`, `5a3ca5c`) para permitir rollback verificable `vc3 → vc2` con `adb install -r -d`.

---

## 2. Exclusiones Declaradas (`NO VERIFICADO` sin Hardware)

- **Impresión física en papel y corte mecánico (`PRB-110`):** `NO VERIFICADO` (validado en red TCP 9100 y bytes ESC/POS con receptor virtual `PRB-116`).
- **Layout de tablet física (`layout-sw600dp` en `PRB-46`):** `NO VERIFICADO` (validado en 2 celulares Android físicos `TERM-01` / `TERM-02`).

---

## 3. Referencia de Commits / Tags (a congelar en D5)

| Repositorio | Tag base intacto | Commit actual en `develop` | Tag objetivo cloud |
|---|---|---|---|
| `restaurante-backend-java` | `v2.0.0-prod` (`6e6a360`) | *(Completar SHA tras merge de PRs finales)* | `v2.1.0-cloud` *(pendiente confirmación)* |
| `restaurante-admin-django` | `v2.0.0-prod` (`82d2360`) | `c208fec` | `v2.1.0-cloud` *(pendiente confirmación)* |
| `restaurante-app-kotlin` | `v2.0.0-prod` (`24ba094`) | `5a3ca5c` | `v2.1.0-cloud` (`5a3ca5c`) |

---

## 4. Riesgos Conocidos y Contactos de Soporte
- Dependencia de conectividad a Internet durante la exposición cloud (mitigación: capturas/video del ensayo y plan de contingencia en `MANUAL-OPERATIVO-2-PAGINAS.md`).
- Contactos War Room: Max (`max.munoz@tecsup.edu.pe`), Jerardo (`jerardo.cutipa@tecsup.edu.pe`), David (`david.rojas.g@tecsup.edu.pe`), Julio (`julio.perez.m@tecsup.edu.pe`).
