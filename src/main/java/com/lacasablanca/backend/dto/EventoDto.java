package com.lacasablanca.backend.dto;

import java.time.LocalDateTime;

public record EventoDto(
        Integer id,
        Integer pedidoId,
        Integer mesaId,
        String estadoAnterior,
        String estadoNuevo,
        Integer usuarioId,
        String motivo,
        LocalDateTime fecha
) {
}
