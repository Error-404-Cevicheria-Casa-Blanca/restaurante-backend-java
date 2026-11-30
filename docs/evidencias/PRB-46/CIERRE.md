# Cierre de Hallazgos H5 y H6 (PRB-46 E2E PostgreSQL) — Backend Java

**Fecha:** 2026-11-30  
**Repositorio:** `restaurante-backend-java`  
**Rama:** `feature/PRB-46-fix-h5-h6-auth-sesion`  
**Commit de código verificado:** `fb5467c` (`fb5467c05f66d62fa47073aea81256621b1c4aae`)  
**Responsable:** Max Erick Muñoz Paredes (Backend Lead)

---

## 1. Hallazgos Cerrados

### H5 — `/api/v1/auth/me` multi-terminal (P1) — CERRADO Y VERIFICADO
- **Causa raíz:** En `AuthService.construirRespuestaLogin`, al iniciar sesión con `terminal_codigo` se cerraban todas las filas abiertas de `sesion_mozo` del usuario sin filtrar por terminal, y `AuthService.obtenerPerfilActual` resolvía `terminal` y `turno` consultando `findFirstByUsuarioIdAndFinIsNullOrderByInicioDesc` (última sesión del usuario en vez de la sesión del token).
- **Decisión de contrato y solución aplicada (Opción A + B combinadas):**
  1. Al iniciar sesión con `terminal_codigo`, solo se cierran las sesiones abiertas previas del usuario **en esa misma terminal** (`term.getId().equals(s.getTerminal().getId())`), manteniendo intactas las sesiones activas en otras terminales (`TERM-01` vs `TERM-02`).
  2. `JwtUtil.generarTokenConSesion` incorpora los claims `sesion_id` y `terminal_codigo` en el JWT emitido, y `JwtAuthenticationFilter` adjunta los `Claims` en `authentication.setDetails(claims)`.
  3. `AuthService.obtenerPerfilActual` resuelve `SesionMozo` directamente por el claim `sesion_id` (y como respaldo por `terminal_codigo`) del token JWT.
  4. `SesionMozo.terminal` y `SesionMozo.turno` conservan `FetchType.LAZY` en la entidad y se cargan mediante `@EntityGraph(attributePaths = {"terminal", "turno"})` en `SesionMozoRepository`.

### H6 — `POST /api/v1/auth/logout` cierra `SesionMozo` (P2) — CERRADO Y VERIFICADO
- **Causa raíz:** `AuthService.cerrarSesion` solo revocaba el hash del token en `token_revocado` sin actualizar `sesion_mozo.fin`.
- **Solución aplicada:**
  1. En `AuthService.cerrarSesion`, antes de revocar el token se invoca `cerrarSesionMozoDeToken(token)`, que extrae `sesion_id` / `terminal_codigo` de los claims del JWT y actualiza `sesion_mozo.fin = OffsetDateTime.now(ZONA_LIMA)` únicamente para la sesión correspondiente a ese token.
  2. Independencia del orden de ejecución entre clases de test: `AuthService.limpiarBloqueos()` limpia tanto los mapas en memoria (`intentosFallidosPorUsuario`, `bloqueoHastaPorUsuario`) como las columnas en base de datos (`usuario.bloqueadoHasta = null`, `usuario.intentosFallidos = 0`), y se invoca en `@BeforeEach` y `@AfterEach` de `AuthRolesPinIntegrationTest` y `AuthControllerTest`.

---

## 2. Trazabilidad de Evidencias Crudas (`docs/evidencias/PRB-46/`)

| Archivo | Descripción | Resultado |
|---|---|---|
| `01-red-h5-h6.txt` | Fase ROJO (`.\mvnw.cmd test -Dtest=AuthControllerTest` antes del fix) | Reproducción exacta: `JSON path "$.terminal.codigo" expected:<TERM-01> but was:<TERM-02>` (`EXIT=1`) |
| `02-green-mvn-verify.txt` | Fase VERDE (`.\mvnw.cmd verify` completo sobre commit `fb5467c`) | `Tests run: 121, Failures: 0, Errors: 0, Skipped: 0`, Checkstyle `0` violaciones, SpotBugs `BugInstance size is 0`, `BUILD SUCCESS` (`EXIT=0`) |
| `03-live-postgres-h5-h6.txt` | Verificación paso a paso en vivo contra PostgreSQL real (`/api/v1/health` `UP`/`db: UP`) | **H5:** `tokenA.terminal = TERM-01` y `tokenB.terminal = TERM-02`. **H6 (Paso 4a — 1ra llamada logout solo con `tokenA`):** cierra únicamente la fila de `TERM-01` (`fin = 2026-11-30 17:02:26.313529-05`) mientras la fila de `TERM-02` permanece con `fin IS NULL` y `GET /auth/me` con `tokenB` sigue activo (`200 OK`, `TERM-02`). **H6 (Paso 4b — 2da llamada logout con `tokenB`):** cierra la fila de `TERM-02` (`fin = 2026-11-30 17:02:26.499053-05`) (`EXIT=0`) |
| `04-git.txt` | Estado del repositorio, `git log -n 2 --stat` del commit de código `fb5467c` | Rama `feature/PRB-46-fix-h5-h6-auth-sesion` limpia (`EXIT=0`) |

---

## 3. Declaración de Ítems No Ejecutados en esta Sesión

- **TLS / Caddy (`casa-blanca.local`) (B04/B09):** `NO VERIFICADO` en esta sesión con dispositivos físicos; la verificación de H5/H6 se ejecutó sobre HTTP local (`http://localhost:8080/api/v1`) contra PostgreSQL real.
