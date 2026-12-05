package com.lacasablanca.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.lacasablanca.backend.dto.EventoDto;
import com.lacasablanca.backend.model.EstadoPedido;
import com.lacasablanca.backend.model.EventoPedido;
import com.lacasablanca.backend.model.Mesa;
import com.lacasablanca.backend.model.Pedido;
import com.lacasablanca.backend.model.Usuario;
import com.lacasablanca.backend.repository.EventoPedidoRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EventoServiceTest {

    @Mock
    private EventoPedidoRepository eventoPedidoRepository;

    @InjectMocks
    private EventoService eventoService;

    @Test
    void listarEventosDesdeMapeaMesaYParaLlevarCorrectamente() {
        Mesa mesa = new Mesa();
        mesa.setId(7);

        Pedido pedidoSalon = new Pedido();
        pedidoSalon.setId(87);
        pedidoSalon.setMesa(mesa);

        Pedido pedidoParaLlevar = new Pedido();
        pedidoParaLlevar.setId(88);
        pedidoParaLlevar.setMesa(null);

        Usuario mozo = new Usuario();
        mozo.setId(2);

        LocalDateTime ahora = LocalDateTime.of(2026, 12, 4, 21, 40, 0);

        EventoPedido ev1 = new EventoPedido(pedidoSalon, null, EstadoPedido.PENDIENTE, mozo, "Creación de pedido");
        ev1.setId(101);
        ev1.setFecha(ahora);

        EventoPedido ev2 = new EventoPedido(
                pedidoParaLlevar, EstadoPedido.PENDIENTE, EstadoPedido.COCINANDO, mozo, "Ítem 12: COCINANDO"
        );
        ev2.setId(102);
        ev2.setFecha(ahora.plusMinutes(1));

        when(eventoPedidoRepository.findIncrementalDesde(eq(100), any()))
                .thenReturn(List.of(ev1, ev2));

        List<EventoDto> resultado = eventoService.listarEventosDesde(100, 50);

        assertThat(resultado).hasSize(2);
        assertThat(resultado.get(0).id()).isEqualTo(101);
        assertThat(resultado.get(0).pedidoId()).isEqualTo(87);
        assertThat(resultado.get(0).mesaId()).isEqualTo(7);
        assertThat(resultado.get(0).estadoAnterior()).isNull();
        assertThat(resultado.get(0).estadoNuevo()).isEqualTo("PENDIENTE");
        assertThat(resultado.get(0).usuarioId()).isEqualTo(2);

        assertThat(resultado.get(1).id()).isEqualTo(102);
        assertThat(resultado.get(1).pedidoId()).isEqualTo(88);
        assertThat(resultado.get(1).mesaId()).isNull();
        assertThat(resultado.get(1).estadoAnterior()).isEqualTo("PENDIENTE");
        assertThat(resultado.get(1).estadoNuevo()).isEqualTo("COCINANDO");
    }

    @Test
    void listarEventosDesdeRechazaDesdeIdNegativo() {
        assertThatThrownBy(() -> eventoService.listarEventosDesde(-1, 50))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("desde_id");
    }

    @Test
    void listarEventosDesdeRechazaLimitFueraDeRango() {
        assertThatThrownBy(() -> eventoService.listarEventosDesde(0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");

        assertThatThrownBy(() -> eventoService.listarEventosDesde(0, 201))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");
    }
}
