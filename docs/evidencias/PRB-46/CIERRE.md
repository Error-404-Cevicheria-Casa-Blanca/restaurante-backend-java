# Cierre de Hallazgos H5 y H6 (PRB-46 E2E PostgreSQL) — Backend Java

**Fecha:** 2026-11-30  
**Repositorio:** `restaurante-backend-java`  
**Rama:** `feature/PRB-46-fix-h5-h6-auth-sesion`  
**Responsable:** Max Erick Muñoz Paredes (Backend Lead)

---

## 1. Hallazgos Cerrados

### H5 — `/api/v1/auth/me` multi-terminal (P1) — CERRADO Y VERIFICADO
- **Causa raíz:** En `AuthService.construirRespuestaLogin`, al iniciar sesión con `terminal_codigo` se cerraban todas las filas abiertas de `sesion_mozo` del usuario sin filtrar por terminal, y `AuthService.obtenerPerfilActual` resolvía `terminal` y `turno` consultando `findFirstByUsuarioIdAndFinIsNullOrderByInicioDesc` (última sesión del usuario en vez de la sesión del token).
- **Decisión de contrato y solución aplicada (Opción A + B combinadas):**
  1. Al iniciar sesión con `terminal_codigo`, solo se cierran las sesiones abiertas previas del usuario **en esa misma terminal** (`term.getId().equals(s.getTerminal().getId())`), manteniendo intactas las sesiones activas en otras terminales (`TERM-01` vs `TERM-02`).
  2. `JwtUtil.generarTokenConSesion` incorpora los claims `sesion_id` y `terminal_codigo` en el JWT emitido, y `JwtAuthenticationFilter` adjunta los `Claims` en `authentication.setDetails(claims)`.
  3. `AuthService.obtenerPerfilActual` resuelve `SesionMozo` directamente por el claim `sesion_id` (y como respaldo por `terminal_codigo`) del token JWT.

### H6 — `POST /api/v1/auth/logout` cierra `SesionMozo` (P2) — CERRADO Y VERIFICADO
- **Causa raíz:** `AuthService.cerrarSesion` solo revocaba el hash del token en `token_revocado` sin actualizar `sesion_mozo.fin`.
- **Solución aplicada:**
  1. En `AuthService.cerrarSesion`, antes de revocar el token se invoca `cerrarSesionMozoDeToken(token)`, que extrae `sesion_id` / `terminal_codigo` de los claims del JWT y actualiza `sesion_mozo.fin = OffsetDateTime.now(ZONA_LIMA)` en base de datos.

---

## 2. Trazabilidad de Evidencias Crudas (`docs/evidencias/PRB-46/`)

| Archivo | Descripción | Resultado |
|---|---|---|
| `01-red-h5-h6.txt` | Fase ROJO (`.\mvnw.cmd test -Dtest=AuthControllerTest` antes del fix) | Reproducción exacta: `JSON path "$.terminal.codigo" expected:<TERM-01> but was:<TERM-02>` (`EXIT=1`) |
| `02-green-mvn-verify.txt` | Fase VERDE (`.\mvnw.cmd verify` completo tras el fix) | `Tests run: 121, Failures: 0, Errors: 0, Skipped: 0`, Checkstyle `0` violaciones, SpotBugs `BugInstance size is 0`, `BUILD SUCCESS` (`EXIT=0`) |
| `03-live-postgres-h5-h6.txt` | Verificación en vivo contra PostgreSQL real (`/api/v1/health` `UP`/`db: UP`) | **H5:** `tokenA.terminal = TERM-01` y `tokenB.terminal = TERM-02`. **H6:** Tras `POST /api/v1/auth/logout`, ambas filas en `sesion_mozo` quedan con `fin` poblado (`2026-11-30 16:10:27-05`) (`EXIT=0`) |
| `04-git.txt` | Estado del repositorio, `git diff --stat` y commit en la rama | Rama `feature/PRB-46-fix-h5-h6-auth-sesion` limpia |

---

## 3. Declaración de Ítems No Ejecutados en esta Sesión

- **TLS / Caddy (`casa-blanca.local`) (B04/B09):** `NO VERIFICADO` en esta sesión con dispositivos físicos; la verificación de H5/H6 se ejecutó sobre HTTP local (`http://localhost:8080/api/v1`) contra PostgreSQL real.
