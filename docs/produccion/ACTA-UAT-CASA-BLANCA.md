# Acta de Pruebas de Aceptación de Usuario (UAT) — Cevichería La Casa Blanca (PRB-70)

- **URL Cloud evaluada:** `https://casablanca-expo.duckdns.org/`
- **Modalidad (marcar la que corresponda al ejecutar):**
  - `[ ]` **UAT remota con cliente** *(solo si asiste dueño o mozo del restaurante)*
  - `[ ]` **Validación interna del equipo** *(si no asiste el cliente; no sustituye la firma del dueño)*
  - Entorno de ejecución: **2 celulares Android físicos** (`TERM-01` / `TERM-02`) y **visor virtual ESC/POS** (`<URL_VISOR_PRIVADA>`).
- **Estado de la sesión:** **`PENDIENTE DE EJECUCIÓN / NO VERIFICADO`**
- **Fecha de sesión:** `____ / ____ / 2026` *(Completar al ejecutar)*
- **Horario:** `____:____ — ____:____ (America/Lima)`
- **Participantes (dejar vacío hasta ejecutar la sesión):**
  - **Dueño / Administrador del Local:** `____________________________________`
  - **Mozo Operativo de Salón:** `____________________________________`
  - **Equipo Técnico Error 404:** `____________________________________`

> **Exclusiones declaradas honestamente (`NO VERIFICADO` sin hardware):**
> - **Impresora térmica física / corte de papel (`PRB-110`):** `NO VERIFICADO` (se valida el flujo real TCP 9100 y los bytes ESC/POS mediante receptor virtual).
> - **Tablet física (`layout-sw600dp` en `PRB-46`):** `NO VERIFICADO` (se ejecuta en 2 celulares Android físicos `TERM-01` y `TERM-02`).

---

## 1. Guion UAT Cloud — Escenarios U1–U12

| # | Escenario | Criterio de Aceptación | Resultado (`CUMPLE` / `PARCIAL` / `NO VERIFICADO`) | Evidencia / Observaciones |
|---|---|---|---|---|
| **U1** | Login por PIN en 2 celulares (`TERM-01` / `TERM-02`) | Ingresa con `<PIN_MOZO>`, muestra terminal y turno correctos | `PENDIENTE` | |
| **U2** | Mapa de mesas | 13 mesas con 4 estados/colores y refresco entre celulares | `PENDIENTE` | |
| **U3** | Abrir mesa / evitar doble ocupación | Estado consistente o respuesta `409 Conflict` controlada | `PENDIENTE` | |
| **U4** | Comanda con notas y modificadores | Se envía por HTTPS a cocina/barra y aparece en KDS Django | `PENDIENTE` | |
| **U5** | Pre-cuenta | Subtotal, IGV 18% y total exactos; ticket visible en `<URL_VISOR_PRIVADA>` | `PENDIENTE` | |
| **U6** | Impresión virtual (`NETWORK` 9100) | Cola `impresion_cola` pasa `PENDIENTE → IMPRESO` y visor muestra ticket | `PENDIENTE` | |
| **U7** | Cobro (`EFECTIVO`, `YAPE`, `PLIN`, `TARJETA`) | Total cuadrado, pago registrado y mesa liberada a `LIBRE` | `PENDIENTE` | |
| **U8** | Pedido Para Llevar | Sin ocupar mesas (`mesa_id=null`), comanda y pre-cuenta correctas | `PENDIENTE` | |
| **U9** | División / fusión / transferencia | Sin `409` inconsistentes; estados coherentes (H10: **`PRB-118` ya fue cerrado (`Listo`) por Max junto con `PRB-114`**, con PR #20 desplegado en el contenedor `java` del VPS; caso pendiente de validación en sesión UAT) | `PENDIENTE` | |
| **U10** | Offline / reconexión | Outbox reintenta sin duplicados (`client_request_id` único) | `PENDIENTE` | |
| **U11** | Reimpresión de pre-cuenta | Genera nuevo trabajo en cola y pasa a `IMPRESO` | `PENDIENTE` | |
| **U12** | Anulación parcial / descuento | Total recalculado y auditoría registrada en `evento_pedido` | `PENDIENTE` | |

---

## 2. Registro de Hallazgos Detectados en UAT

| ID Hallazgo | Descripción | Severidad | Acción Correctiva | Estado |
|---|---|---|---|---|
| **H-UAT-01** | Reimpresión de pre-cuenta y consulta de estado sin bloquear la comanda (`PRB-73` / `PRB-106`) | ALTA | Endpoints `/impresion` y `/precuenta/reimprimir` + cola `impresion_cola` | CERRADO EN CÓDIGO |
| **H-UAT-02** | Anulación parcial de ítem con motivo obligatorio y recálculo automático (`PRB-53` / `PRB-77`) | MEDIA | Endpoint `POST /api/v1/pedidos/{id}/items/{itemId}/anular` | CERRADO EN CÓDIGO |
| **H-UAT-03** | Diferenciar pedidos `PARA_LLEVAR` con nombre de cliente sin ocupar mesas (`PRB-79` / `PRB-94`) | BAJA | Campos `tipo_pedido` y `cliente_nombre` | CERRADO EN CÓDIGO |
| *(Nuevos)* | *(Registrar aquí cualquier hallazgo de la sesión remota)* | | | |

---

## 3. Conformidad y Firmas (PENDIENTE DE EJECUCIÓN / NO VERIFICADO)

- **Estado Actual UAT:** **`PENDIENTE DE EJECUCIÓN / NO VERIFICADO`**
- **Declaración de integridad:** No se registran asistentes, fechas ni firmas de una sesión no ejecutada. `PRB-70` permanece en estado `TEST` en Jira hasta ejecutar la sesión y adjuntar el acta firmada en `docs/evidencias/PRB-70/` y en Jira.

| Rol | Nombre Completo | Firma | Fecha |
|---|---|---|---|
| Dueño / Administración — Cevichería La Casa Blanca | | `PENDIENTE` | |
| Mozo Operativo de Salón | | `PENDIENTE` | |
| Responsable QA / DevOps — Equipo Error 404 | | `PENDIENTE` | |
