# Manual Operativo Rápido (2 Páginas) y Plan de Contingencia Cloud — Cevichería La Casa Blanca (PRB-71)

---

## PÁGINA 1: OPERACIÓN DIARIA EN SALÓN, COCINA Y CAJA (ENTORNO CLOUD HTTPS)

### 1. Acceso y Apertura del Turno
1. Verificar conectividad a Internet estable en la estación de Caja/Cocina y en los **2 celulares Android** de salón (`TERM-01` y `TERM-02`).
2. Abrir en el navegador el **Panel Administrativo / KDS / Caja**:
   - **URL pública HTTPS:** `https://casablanca-expo.duckdns.org/`
   - **Verificación de salud del sistema:** `https://casablanca-expo.duckdns.org/health` (debe responder `status: "UP"`, `db: "UP"`).
   - **Acceso al panel:** ingresar con el usuario administrador y `<PASSWORD_PANEL>` (entregada por canal privado).
3. Iniciar la **Sesión de Caja** con el monto inicial de sencillo.
4. Verificar el **Visor Virtual de Tickets (ESC/POS 9100)** en `<URL_VISOR_PRIVADA>` *(nota: para la exposición se usa receptor virtual; la impresora térmica física `PRB-110` queda declarada como `NO VERIFICADO`)*.

### 2. Flujo del Mozo en Celular Android (`TERM-01` / `TERM-02`)
1. **Ingreso Rápido:** Ingresar con usuario (`mozo_01` / `mozo_02`) y `<PIN_MOZO>` de 4 dígitos (5 intentos fallidos bloquean la cuenta por 15 minutos; el Administrador puede desbloquearla desde el panel).
2. **Abrir Mesa y Enviar Comanda:**
   - Seleccionar una mesa `LIBRE` (verde) entre las **13 mesas** (7 en Primer piso, 6 en Segundo piso).
   - Agregar platos y bebidas, eligiendo **modificadores** (`Sin cebolla`, `Extra ají`, etc.) y notas si el cliente lo solicita.
   - Pulsar **Enviar Comanda**. El pedido viaja por HTTPS a `https://casablanca-expo.duckdns.org/api/v1/pedidos`, aparece en el KDS de **Cocina/Bar** y encola el ticket en el receptor virtual (`PENDIENTE → IMPRESO`).
3. **Operaciones Especiales de Mesa:**
   - **Dividir Cuenta:** Separa ítems en una sub-cuenta independiente para cobro individual.
   - **Fusionar / Transferir:** Une dos mesas o traslada a los clientes a otra mesa libre conservando la trazabilidad.
   - **Pedido Para Llevar:** Botón **Nuevo Pedido Para Llevar**, ingresando el nombre del cliente sin ocupar las 13 mesas físicas.
4. **Pre-Cuenta y Cobro:**
   - Pulsar **Solicitar Pre-Cuenta** (`POST /api/v1/mesas/{id}/precuenta`). Verificar el ticket en `<URL_VISOR_PRIVADA>`. Si ocurre un error de envío, pulsar **Reimprimir**.
   - Registrar el cobro (`EFECTIVO`, `YAPE`, `PLIN` o `TARJETA`, incluyendo pagos mixtos). La mesa vuelve automáticamente a estado `LIBRE`.

### 3. Cierre del Turno
1. Realizar el **Arqueo y Cierre de Caja** en `https://casablanca-expo.duckdns.org/` comparando efectivo físico vs. `monto_esperado`.
2. El servidor cloud ejecuta respaldo periódico de PostgreSQL (`pg_dump -Fc`) en el VPS con verificación de restauración en `casablanca_restore_test`.

---

## PÁGINA 2: PLAN DE CONTINGENCIA CLOUD Y CONTACTOS DE SOPORTE

### 1. Qué hacer ante incidentes en pleno servicio o exposición

| Incidente | Acción Inmediata (Menos de 1 minuto) | Recuperación |
|---|---|---|
| **Microcorte de Internet en celular** | La app muestra banner offline y encola el pedido en el outbox local con `Idempotency-Key` (`client_request_id`), sin duplicar platos al reconectar. | Automática al recuperar Wi-Fi o datos móviles. |
| **Caída total de Internet / Cloud no responde** | 1) Verificar `https://casablanca-expo.duckdns.org/health` desde datos móviles. 2) En servicio real, pasar a **Talonario Físico de Contingencia** numerado en Caja y anotar comandas en papel/teléfono. 3) En exposición, presentar el respaldo offline (capturas, tickets `.html`/`.txt` y video del ensayo) declarando la contingencia sin improvisar datos. | Al restablecerse Internet/cloud, regularizar los cobros pendientes en Caja. |
| **Servicio caído en el VPS (502 / 503)** | El responsable de infraestructura revisa `docker compose ps` y `docker compose logs --tail=100 java django worker receptor caddy` en el VPS y ejecuta `docker compose restart <servicio>`. | Menos de 60 segundos; verificar `GET /health` en `200 UP/UP`. |
| **Fallo del receptor virtual de impresión** | La comanda **NO se pierde ni se bloquea**. Reiniciar contenedores `receptor` y `worker` en el VPS y pulsar **Reimprimir** desde el celular. | Inmediata; confirmar transición `PENDIENTE → IMPRESO`. |
| **Fallo de un celular de salón** | Continuar operando desde el segundo celular de respaldo (`TERM-02` / `TERM-01`) o reinstalar el APK release firmado por USB. | Inmediata con el segundo equipo. |

### 2. Directorio de Soporte Técnico (War Room & Exposición)

- **Backend Java / VPS Cloud / HTTPS:** Max Erick Muñoz Paredes (`max.munoz@tecsup.edu.pe`)
- **Base de Datos / Panel Django / Receptor Virtual:** Jerardo Cutipa (`jerardo.cutipa@tecsup.edu.pe`)
- **App Móvil Android (Celulares Salón):** David Gabriel Rojas García (`david.rojas.g@tecsup.edu.pe`)
- **QA / DevOps / UAT / Release:** Julio Alexander Pérez Muñoz (`julio.perez.m@tecsup.edu.pe`)
- **Cobertura War Room:** Guardia activa previa y durante la exposición (soporte remoto y presencial).
