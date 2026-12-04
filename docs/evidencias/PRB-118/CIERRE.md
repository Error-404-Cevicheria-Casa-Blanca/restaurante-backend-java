# Evidencia de Cierre — PRB-118: H10 — División de Mesa con Varios Pedidos Activos (Opción A)

- **Issue Jira:** `PRB-118` (Historia bajo Epic `PRB-105` — Resolución del hallazgo `H10` sin duplicar `PRB-75` ni `PRB-46`)
- **Responsable:** Max Erick Muñoz Paredes
- **Rama:** `feature/PRB-118-h10-division-multipedido` → `develop`
- **Fecha:** 2026-12-03
- **Estado:** COMPLETADO Y VERIFICADO

---

## 1. Decisión de Contrato (`DEC-07`: Opción A — Soporte Multi-Pedido Real en Backend Java)

Se adoptó la **Opción A (soporte multi-pedido real)** en `POST /api/v1/mesas/{id}/dividir` (`PedidoService.dividirMesa`), de modo que el backend opera sobre todos los pedidos activos (`estado` distinto de `COBRADO` y `ANULADO`) de la mesa origen sin exigir cambios adicionales en el APK Android (`versionCode = 3`):

1. **Resolución multi-pedido de `item_ids`:**
   - Anteriormente `PedidoService.dividirMesa` consultaba únicamente `pedidosActivos.get(0)` (el pedido más reciente), devolviendo `404` si el mozo o cajero separaba ítems pertenecientes a un pedido previo (por ejemplo, tras una fusión de mesas o segunda comanda activa en la misma mesa).
   - Ahora cada `item_id` solicitado se ubica en cualquiera de los pedidos activos de la mesa origen (`duenoPorItem`), validando que no existan `item_ids` nulos ni duplicados (`400 Bad Request`).
2. **Invariante de mesa origen no vacía sobre el total activo de la mesa:**
   - Se exige `1 <= item_ids.size < total_items_activos_mesa_origen` (`409 Conflict` si se intentan trasladar absolutamente todos los ítems activos de la mesa).
   - Si un sub-pedido activo queda con `0` ítems tras mover sus líneas hacia el `pedido_nuevo` (quedando al menos otro pedido activo con ítems en la mesa origen), dicho sub-pedido vacío transiciona limpiamente a `ANULADO` con motivo de trazabilidad (`"Ítems trasladados por división hacia pedido #N"`), evitando pedidos vacíos en KDS y en `GET /api/v1/mesas/{id}/cuenta`.
3. **Conservación estricta de montos y estado de preparación:**
   - Se preserva `estadoItem` y `modificadoresJson` en cada detalle trasladado.
   - `total_combinado` refleja la suma exacta de todos los pedidos activos remanentes en la mesa origen más el `pedido_nuevo` en la mesa destino.
4. **Contrato actualizado:**
   - Documentado en `docs/contratos/API-v1.md` incluyendo nota explícita de convivencia con la vista móvil actual (`GET /api/v1/pedidos?mesa_id=X`).

---

## 2. Resultados de Calidad y Pruebas (`mvn clean verify`)

- **Suite total:** `122` tests ejecutados, `0` fallos, `0` errores (`BUILD SUCCESS`).
- **Prueba de integración específica (`MesaDivisionFusionTransferenciaIntegrationTest`):** `5/5` tests pasando, incluyendo el nuevo escenario `dividirMesaConMultiplesPedidosActivosSoportaCualquierPedidoActivo` (fusión de 2 pedidos activos en Mesa 1, rechazo `409` al intentar mover el 100% de ítems de ambos pedidos, y división exitosa combinando ítems de ambos pedidos hacia Mesa 3 cuadrando `S/ 48.00 + S/ 50.00 = S/ 98.00`).
- **Checkstyle:** `0` violaciones.
- **SpotBugs:** `0` bugs (`BugInstance size is 0`).

---

## 3. Archivos de Evidencia Cruda Adjuntos

- `docs/evidencias/PRB-118/01-tests-y-spotbugs.txt`: Salida cruda de `MesaDivisionFusionTransferenciaIntegrationTest` + `spotbugs:check` + `checkstyle:check`.
- `docs/evidencias/PRB-118/02-jacoco-resumen.txt`: Resumen de cobertura JaCoCo generado tras la suite completa (`122` tests).
