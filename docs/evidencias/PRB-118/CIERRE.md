# Evidencia de Cierre — PRB-118: H10 — División Multi-Pedido (Opción A), Concurrencia, Autorización y Trazabilidad

- **Issue Jira:** `PRB-118` (Historia bajo Epic `PRB-105` — Resolución del hallazgo `H10` sin duplicar `PRB-75` ni `PRB-46`)
- **Responsable:** Max Erick Muñoz Paredes
- **Rama:** `feature/PRB-118-h10-division-multipedido` → `develop` (PR #20)
- **Fecha:** 2026-12-03
- **Estado:** COMPLETADO Y VERIFICADO

---

## 1. Alcance Implementado y Ajustes de Revisión Incorporados

1. **Decisión de Contrato `H10` (`DEC-07`: Opción A — Soporte Multi-Pedido Real en `POST /api/v1/mesas/{id}/dividir`):**
   - `PedidoService.dividirMesa` resuelve cada `item_id` sobre **todos los pedidos activos** (`estado` distinto de `COBRADO` y `ANULADO`) de la mesa origen, manteniendo el invariante `1 <= item_ids.size < total_items_activos_mesa_origen` (`409 Conflict` si se intentan trasladar todos), rechazando `item_ids` nulos o duplicados (`400 Bad Request`), preservando `estadoItem` y `modificadoresJson`, y pasando sub-pedidos vaciados a `ANULADO` con motivo de trazabilidad hacia el nuevo pedido.
2. **Eliminación de N+1 en consultas por mesa (`PedidoRepository.java`):**
   - Se anotó `findByMesaIdOrderByFechaCreacionDesc` con `@EntityGraph(attributePaths = {"detalles", "detalles.producto", "mozo", "mesa"})`, resolviendo pedidos y líneas en un único `SELECT` con `JOIN`.
3. **Manejo explícito de Concurrencia Optimista `@Version` (`GlobalExceptionHandler.java`):**
   - Se registró `@ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})` respondiendo `409 Conflict` en lugar de `500` ante modificaciones concurrentes desde dos terminales.
4. **Autorización por mesa/autoría en Anulación (`PedidoService.validarAutorizacionAnulacion`):**
   - Cuando el solicitante tiene rol `MOZO`, `POST /api/v1/pedidos/{id}/anular`, `POST /api/v1/pedidos/{id}/items/{itemId}/anular` y `PATCH /api/v1/pedidos/{id}/estado` (`ANULADO`) verifican que el mozo coincida con `pedido.mozo` o `pedido.mesa.mozo`, devolviendo `403 Forbidden` si intenta anular el pedido de otro mozo (`CAJERO` y `ADMIN` conservan facultad supervisora).
5. **Exposición de SHA de Commit en `/version` y `/api/v1/version` (`HealthController.java` + `git-commit-id-maven-plugin`):**
   - Genera `git.properties` en el build (`failOnNoGitDirectory=false` para compatibilidad Docker) y expone el campo `"commit"` (con fallback a variable `APP_GIT_SHA`), permitiendo auditar directamente el commit desplegado en el VPS.

---

## 2. Archivos de Evidencia Cruda Literal (`EXIT=0`)

- `docs/evidencias/PRB-118/01-mvn-verify.txt`: Salida literal completa de `mvn -B clean verify` con `EXIT=0` (`124` tests ejecutados, `0` fallos, `0` Checkstyle, `0` SpotBugs). *(Nota: en entorno local Windows se compila con JDK 21 `--release 17`, mientras que GitHub Actions CI compila con Temurin JDK 17).*
- `docs/evidencias/PRB-118/02-jacoco.csv`: Archivo `target/site/jacoco/jacoco.csv` literal crudo generado por `jacoco-maven-plugin`.
- `docs/evidencias/PRB-118/03-cloud-mesa1-curl.txt`: Salida literal de `curl.exe -i -s` con `EXIT=0` contra `https://casablanca-expo.duckdns.org/api/v1/pedidos?mesa_id=1` y `/api/v1/mesas/1/cuenta`, evidenciando el pedido `#2` en estado `ANULADO` y el pedido `#1` intacto en `SERVIDO` (`S/ 48.00`, `print-mesa-1-1` en `IMPRESO`).
- `docs/evidencias/PRB-85/04-cloud-h5-h6-verificacion.txt`: Salida literal de `curl.exe -i -s` con `EXIT=0` demostrando `H5` y `H6` en producción.
- `docs/evidencias/PRB-106/03-cloud-impresion-cola.txt`: Salida literal de `curl.exe -i -s` con `EXIT=0` de `/api/v1/mesas/1/impresion`.
