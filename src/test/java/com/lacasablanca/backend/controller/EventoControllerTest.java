package com.lacasablanca.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.lacasablanca.backend.model.EstadoPedido;
import com.lacasablanca.backend.model.EventoPedido;
import com.lacasablanca.backend.model.Mesa;
import com.lacasablanca.backend.model.Pedido;
import com.lacasablanca.backend.model.Rol;
import com.lacasablanca.backend.model.Usuario;
import com.lacasablanca.backend.repository.EventoPedidoRepository;
import com.lacasablanca.backend.repository.MesaRepository;
import com.lacasablanca.backend.repository.PedidoRepository;
import com.lacasablanca.backend.repository.RolRepository;
import com.lacasablanca.backend.repository.UsuarioRepository;
import com.lacasablanca.backend.security.JwtUtil;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EventoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private MesaRepository mesaRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private EventoPedidoRepository eventoPedidoRepository;

    private String adminToken;
    private String mozoToken;
    private EventoPedido eventoGuardado;

    @BeforeEach
    void setUp() {
        Rol rolAdmin = rolRepository.findByNombre("ADMIN")
                .orElseGet(() -> rolRepository.save(new Rol("ADMIN")));
        Rol rolMozo = rolRepository.findByNombre("MOZO")
                .orElseGet(() -> rolRepository.save(new Rol("MOZO")));

        Usuario admin = usuarioRepository.findByUsername("admin_eventos_test")
                .orElseGet(() -> {
                    Usuario u = new Usuario();
                    u.setUsername("admin_eventos_test");
                    u.setClaveHash("$2b$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha");
                    u.setRol(rolAdmin);
                    return usuarioRepository.save(u);
                });

        Usuario mozo = usuarioRepository.findByUsername("mozo_eventos_test")
                .orElseGet(() -> {
                    Usuario u = new Usuario();
                    u.setUsername("mozo_eventos_test");
                    u.setClaveHash("$2b$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha");
                    u.setRol(rolMozo);
                    return usuarioRepository.save(u);
                });

        Mesa mesa = new Mesa();
        mesa.setNumero(99);
        mesa.setCapacidad(4);
        mesa.setUbicacion("Primer piso");
        mesa.setEstado(com.lacasablanca.backend.model.EstadoMesa.OCUPADA);
        mesa = mesaRepository.save(mesa);

        Pedido pedido = new Pedido();
        pedido.setMesa(mesa);
        pedido.setMozo(mozo);
        pedido.setEstado(EstadoPedido.PENDIENTE);
        pedido.setTotal(new BigDecimal("48.00"));
        pedido = pedidoRepository.save(pedido);

        eventoGuardado = eventoPedidoRepository.save(
                new EventoPedido(pedido, null, EstadoPedido.PENDIENTE, mozo, "Creación de pedido")
        );

        adminToken = jwtUtil.generarToken(admin.getId(), admin.getUsername(), "ADMIN");
        mozoToken = jwtUtil.generarToken(mozo.getId(), mozo.getUsername(), "MOZO");
    }

    @Test
    void listarEventosSinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/api/v1/eventos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarEventosComoMozoDevuelve403() throws Exception {
        mockMvc.perform(get("/api/v1/eventos")
                        .header("Authorization", "Bearer " + mozoToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void listarEventosComoAdminDevuelveEventosIncrementalesEnSnakeCase() throws Exception {
        mockMvc.perform(get("/api/v1/eventos")
                        .param("desde_id", String.valueOf(eventoGuardado.getId() - 1))
                        .param("limit", "10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(eventoGuardado.getId()))
                .andExpect(jsonPath("$[0].pedido_id").value(eventoGuardado.getPedido().getId()))
                .andExpect(jsonPath("$[0].mesa_id").value(eventoGuardado.getPedido().getMesa().getId()))
                .andExpect(jsonPath("$[0].estado_nuevo").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].motivo").value("Creación de pedido"));
    }

    @Test
    void listarEventosConParametroInvalidoDevuelve400() throws Exception {
        mockMvc.perform(get("/api/v1/eventos")
                        .param("desde_id", "-5")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").exists());
    }
}
