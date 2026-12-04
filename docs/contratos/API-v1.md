# Contrato REST v1 (Spring Boot ↔ App Kotlin)

Leyenda: **[CONFIRMADO]** = escrito en una historia de Jira / verificado en código. **[PROPUESTA]** = el equipo aún no lo definió; usar con una marca de supuesto y confirmar con el dueño del módulo.

## Convenciones
- Base URL: emulador Android `http://10.0.2.2:8080/` · **tablets reales** `http://<IP-LAN-de-la-PC-central>:8080/` (el servidor corre en la PC del local) **[PROPUESTA D15]**; configurable, no fija en el código. HTTP en claro solo en `debug` (network security config), nunca en `release`.
- Autenticación: header `Authorization: Bearer <jwt>` en todo salvo `/auth/login` **[CONFIRMADO: JWT]**.
- JSON en snake_case **[CONFIRMADO D5]**.
- Errores: cuerpo `{"mensaje": "texto legible"}` **[CONFIRMADO]**.
- Precios e IGV (D13): Los precios en carta **incluyen IGV (18%)**. El backend expone desglose informativo: `subtotal = total / 1.18` e `igv = total - subtotal` calculados con `BigDecimal`, escala 2 y `HALF_UP` **[CONFIRMADO D13]**.

## POST /api/v1/auth/login  (HU-01 / PRB-85)
Request **[CONFIRMADO D4 / PRB-85]**: `{"usuario": "string", "clave": "string", "terminal_codigo": "string (opcional)"}`
- 200 **[CONFIRMADO]**: JWT que contiene id de usuario (`sub`) y rol (`rol`), con perfil profesional, turno y terminal.
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tipo": "Bearer",
  "usuario": {
    "id": 1,
    "nombre": "mozo_01",
    "nombre_visible": "Mozo Salón (Piso 1)",
    "rol": "MOZO",
    "turno": {
      "id": 1,
      "nombre": "Mañana",
      "inicio": "08:00:00",
      "fin": "16:00:00"
    },
    "terminal": {
      "id": 1,
      "codigo": "TERM-01",
      "nombre": "Tablet Salón Principal"
    }
  },
  "fecha_hora_servidor": "2026-11-10T21:40:00-05:00"
}
```
- 400: terminal_codigo inválido o inactivo (`{"mensaje": "Terminal inválida o no registrada: ..."}`).
- 401 **[CONFIRMADO]**: credenciales inválidas, mensaje claro y **genérico** (`{"mensaje": "Usuario o contraseña incorrectos"}`).
- Token expirado en endpoint protegido → 403 **[CONFIRMADO, ver D9]**.

## POST /api/v1/auth/pin  (PRB-54 / PRB-85)
Request: `{"usuario": "string", "pin": "string (4 dígitos)", "terminal_codigo": "string (opcional)"}`
- 200: Retorna `LoginResponse` completo igual a `/api/v1/auth/login`.
- 400: PIN con formato inválido o terminal no registrada.
- 401: Usuario o PIN incorrectos.
- 423: Cuenta bloqueada temporalmente tras 5 intentos fallidos (15 min).

## GET /api/v1/auth/me  (PRB-85)
Headers: `Authorization: Bearer <token>`
- 200: Perfil operativo completo del usuario autenticado:
```json
{
  "usuario_id": "1",
  "roles": [{"authority": "ROLE_MOZO"}],
  "usuario": {
    "id": 1,
    "nombre": "mozo_01",
    "nombre_visible": "Mozo Salón (Piso 1)",
    "rol": "MOZO",
    "turno": {
      "id": 1,
      "nombre": "Mañana",
      "inicio": "08:00:00",
      "fin": "16:00:00"
    },
    "terminal": {
      "id": 1,
      "codigo": "TERM-01",
      "nombre": "Tablet Salón Principal"
    }
  },
  "turno": {
    "id": 1,
    "nombre": "Mañana",
    "inicio": "08:00:00",
    "fin": "16:00:00"
  },
  "terminal": {
    "id": 1,
    "codigo": "TERM-01",
    "nombre": "Tablet Salón Principal"
  },
  "fecha_hora_servidor": "2026-11-10T21:40:00-05:00"
}
```
- 401: Sin token o token revocado (`{"mensaje": "No autorizado: Token JWT requerido o inválido"}`).
- **Multi-terminal por token (PRB-46 / H5 — CONFIRMADO 30/11/2026)**: Cuando se inicia sesión con `terminal_codigo`, el JWT incluye los claims `sesion_id` y `terminal_codigo`, y solo se cierran las sesiones previas del usuario en esa misma terminal (sin cerrar sesiones activas del usuario en otras terminales). `GET /api/v1/auth/me` resuelve `terminal` y `turno` a partir de la `SesionMozo` vinculada al token JWT, garantizando que cada tablet conserve su propia terminal aunque compartan el mismo usuario.

## POST /api/v1/auth/logout  (PRB-54 / PRB-46 H6)
Headers: `Authorization: Bearer <token>`
- 204 No Content **[CONFIRMADO PRB-46 / H6 — 30/11/2026]**: Cierra la `SesionMozo` asociada al token (`sesion_mozo.fin = NOW()`) y revoca el token JWT en `token_revocado` (cualquier uso posterior del token en endpoints protegidos responde `401 Unauthorized`).

## GET /api/v1/mesas  (HU-02)
- 200 **[CONFIRMADO]**: lista JSON con `id`, `numero`, `capacidad`, `ubicacion`, `estado`.
```json
[{"id":1,"numero":1,"capacidad":4,"ubicacion":"Primer piso","estado":"LIBRE"}]
```
- `estado` **[CONFIRMADO D2]**: `LIBRE | OCUPADA | ATENDIDA | CUENTA_SOLICITADA`.
- 401 sin token **[CONFIRMADO]**.

## PATCH /api/v1/mesas/{id}/estado  (HU-02 / PRB-40)
Request **[CONFIRMADO]**: `{"estado":"OCUPADA"}` → 200 **[CONFIRMADO]** con la mesa actualizada.
- Roles permitidos: `MOZO` y `ADMIN` **[CONFIRMADO]**.
- **Máquina de Estados de Mesa (PRB-40)**:
  * `LIBRE` → `ATENDIDA` (mozo abre comanda), `OCUPADA` (pedido directo).
  * `ATENDIDA` → `LIBRE` (cancelación o liberación PRB-39), `OCUPADA` (confirmación de comanda).
  * `OCUPADA` → `CUENTA_SOLICITADA` (cliente pide la cuenta), `LIBRE` (liberación administrativa).
  * `CUENTA_SOLICITADA` → `LIBRE` (cobro y liberación), `OCUPADA` (cliente reanuda pedido).
- 400 estado inválido (`{"mensaje": "Estado de mesa inválido. Valores permitidos: LIBRE, OCUPADA, ATENDIDA, CUENTA_SOLICITADA"}`).
- 401 sin token.
- 404 mesa inexistente (`{"mensaje": "Mesa no encontrada con ID: X"}`).
- 409 Conflicto **[CONFIRMADO PRB-40]**:
  * Mesa no disponible (ya tomada por otro mozo): `{"mensaje": "La mesa X no está disponible. Estado actual: Y"}`.
  * Transición no permitida por máquina de estados: `{"mensaje": "Transición de estado no permitida: de X a Y para la mesa Z"}`.
  * Reintento de mismo estado en ATENDIDA u OCUPADA: `{"mensaje": "La mesa X ya se encuentra en estado Y"}`.
  * Concurrencia optimista atómica (D7 DDL Ownership): `{"mensaje": "Conflicto de concurrencia: la mesa X cambió a estado Y por otra operación"}`.
- **Idempotencia (PRB-40)**:
  * Reintentar `LIBRE` sobre mesa en `LIBRE` o `CUENTA_SOLICITADA` sobre mesa en `CUENTA_SOLICITADA` es un no-op idempotente y retorna 200 OK.
  * Reintentar `ATENDIDA` o `OCUPADA` sobre una mesa ya tomada retorna 409 Conflict para evitar que un segundo mozo entre.
- **Auditoría interna de mesa (PRB-40)**:
  * Al pasar de `LIBRE` a `ATENDIDA` u `OCUPADA`, el backend vincula `mozo_id` (a partir del subject del JWT) y registra `fecha_apertura = NOW()`.
  * Al pasar a `LIBRE`, se registra `fecha_cierre = NOW()`.
  * Por diseño de contrato y para preservar la compatibilidad estricta con la app Android, estos campos se gestionan en base de datos y no se exponen en el DTO de `GET /api/v1/mesas` ni en `MesaDto`.

## GET /api/v1/categorias · GET /api/v1/productos  (D6) **[CONFIRMADO]**
- Protegidos con token JWT (401 sin token) **[CONFIRMADO]**.
- `GET /api/v1/categorias`: `[{"id":1,"nombre":"Entradas"},{"id":2,"nombre":"Platos de Fondo"},...]`
- `GET /api/v1/productos` (soporta filtro opcional `?categoria_id=`):
```json
[
  {
    "id": 1,
    "nombre": "Ceviche Clásico",
    "descripcion": "Pescado fresco marinado en limón",
    "precio": 48.00,
    "disponible": true,
    "categoria_id": 2,
    "imagen_url": "https://lacasablanca.pe/ceviche.jpg",
    "estacion": "BARRA_FRIA"
  }
]
```
Estaciones operativas (RF-08): `BARRA_FRIA`, `COCINA_CALIENTE`, `BEBIDAS`, `POSTRES` **[CONFIRMADO]**.

## POST /api/v1/pedidos  (HU-04 / PRB-20) **[CONFIRMADO]**
Request:
```json
{"mesa_id":7,"items":[{"producto_id":1,"cantidad":2,"notas":"sin picante"}]}
```
- 201 **[CONFIRMADO]**: Registro transaccional `@Transactional`. La mesa pasa automáticamente a `OCUPADA`. Precio unitario copiado de la base de datos con cálculo `BigDecimal` (escala 2, `HALF_UP`).
Respuesta:
```json
{
  "id": 1,
  "mesa_id": 7,
  "mozo_id": 2,
  "mozo_nombre": "mozo_01",
  "estado": "PENDIENTE",
  "subtotal": 81.36,
  "igv": 14.64,
  "total": 96.00,
  "fecha_creacion": "2026-10-30T01:18:17",
  "items": [
    {
      "id": 1,
      "producto_id": 1,
      "producto_nombre": "Ceviche Clásico",
      "estacion": "BARRA_FRIA",
      "precio_unitario": 48.00,
      "cantidad": 2,
      "notas": "sin picante",
      "subtotal": 96.00
    }
  ],
  "items_por_estacion": {
    "BARRA_FRIA": [ ... ]
  }
}
```
- 400 **[CONFIRMADO]**: Lista de items vacía o cantidad < 1.
- 404 **[CONFIRMADO]**: Mesa, producto o mozo no encontrado.
- 409 **[CONFIRMADO]**: Mesa no disponible (ya está `OCUPADA` o `CUENTA_SOLICITADA`) o producto no disponible (`disponible=false`).
- Fallo en un detalle → Rollback completo `@Transactional` (la mesa permanece en `LIBRE` y no se persiste el pedido) **[CONFIRMADO]**.

## POST /api/v1/mesas/{id}/dividir  (PRB-75 / PRB-118 — H10 Opción A) **[CONFIRMADO]**
Request:
```json
{"item_ids": [12, 15], "mesa_destino_id": 3}
```
- **Decisión de contrato H10 (`PRB-118` — Opción A: soporte multi-pedido real):**
  - El backend resuelve cada `item_id` sobre **todos los pedidos activos** (`estado` distinto de `COBRADO` y `ANULADO`) de la mesa origen, permitiendo dividir ítems del pedido más reciente, de pedidos previos o combinados tras una fusión de mesas.
  - **Invariante de mesa origen no vacía:** se exige `1 <= item_ids.size < total_items_activos_mesa_origen` (si se intentan mover todos los ítems activos de la mesa, responde `409 Conflict`). No se aceptan `item_ids` nulos ni duplicados (`400 Bad Request`).
  - Si uno de los sub-pedidos activos de la mesa origen queda con `0` ítems tras trasladar sus líneas (existiendo otro pedido activo remanente en la mesa origen), dicho sub-pedido vacío pasa automáticamente a `ANULADO` con motivo de trazabilidad hacia el nuevo pedido, evitando comandas vacías en KDS/cuenta.
  - `total_combinado` refleja la suma exacta de todos los pedidos activos remanentes en la mesa origen más el `pedido_nuevo` en la mesa destino.
  - **Nota de convivencia con UI Android (`vc3`):** `GET /api/v1/pedidos?mesa_id=X` devuelve el arreglo completo de pedidos ordenado por `fecha_creacion DESC`; la vista móvil actual muestra en lectura el pedido activo más reciente, mientras que `GET /api/v1/mesas/{id}/cuenta` y `POST /api/v1/mesas/{id}/dividir` soportan múltiples pedidos activos sin conflicto.
