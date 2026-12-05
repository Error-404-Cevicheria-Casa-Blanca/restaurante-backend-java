package com.lacasablanca.backend.service;

import com.lacasablanca.backend.dto.EventoDto;
import com.lacasablanca.backend.model.EventoPedido;
import com.lacasablanca.backend.model.Mesa;
import com.lacasablanca.backend.model.Pedido;
import com.lacasablanca.backend.model.Usuario;
import com.lacasablanca.backend.repository.EventoPedidoRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventoService {

    private static final int MAX_LIMIT = 200;

    private final EventoPedidoRepository eventoPedidoRepository;

    public EventoService(EventoPedidoRepository eventoPedidoRepository) {
        this.eventoPedidoRepository = eventoPedidoRepository;
    }

    @Transactional(readOnly = true)
    public List<EventoDto> listarEventosDesde(int desdeId, int limit) {
        if (desdeId < 0) {
            throw new IllegalArgumentException("Parámetro inválido: desde_id debe ser mayor o igual a 0");
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("Parámetro inválido: limit debe estar entre 1 y " + MAX_LIMIT);
        }

        List<EventoPedido> eventos = eventoPedidoRepository.findIncrementalDesde(
                desdeId,
                PageRequest.of(0, limit)
        );

        return eventos.stream()
                .map(this::toDto)
                .toList();
    }

    private EventoDto toDto(EventoPedido evento) {
        Pedido pedido = evento.getPedido();
        Mesa mesa = pedido != null ? pedido.getMesa() : null;
        Usuario usuario = evento.getUsuario();

        return new EventoDto(
                evento.getId(),
                pedido != null ? pedido.getId() : null,
                mesa != null ? mesa.getId() : null,
                evento.getEstadoAnterior() != null ? evento.getEstadoAnterior().name() : null,
                evento.getEstadoNuevo() != null ? evento.getEstadoNuevo().name() : null,
                usuario != null ? usuario.getId() : null,
                evento.getMotivo(),
                evento.getFecha()
        );
    }
}
