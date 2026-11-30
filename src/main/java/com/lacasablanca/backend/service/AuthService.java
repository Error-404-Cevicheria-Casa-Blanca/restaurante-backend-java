package com.lacasablanca.backend.service;

import com.lacasablanca.backend.dto.LoginRequest;
import com.lacasablanca.backend.dto.LoginResponse;
import com.lacasablanca.backend.dto.PinLoginRequest;
import com.lacasablanca.backend.dto.TerminalDto;
import com.lacasablanca.backend.dto.TurnoDto;
import com.lacasablanca.backend.dto.UsuarioDto;
import com.lacasablanca.backend.exception.CuentaBloqueadaException;
import com.lacasablanca.backend.model.SesionMozo;
import com.lacasablanca.backend.model.Terminal;
import com.lacasablanca.backend.model.Turno;
import com.lacasablanca.backend.model.Usuario;
import com.lacasablanca.backend.repository.SesionMozoRepository;
import com.lacasablanca.backend.repository.TerminalRepository;
import com.lacasablanca.backend.repository.TurnoRepository;
import com.lacasablanca.backend.repository.UsuarioRepository;
import com.lacasablanca.backend.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
public class AuthService {

    public static final String MENSAJE_CREDENCIALES_INVALIDAS = "Usuario o contraseña incorrectos";
    public static final String MENSAJE_PIN_INVALIDO = "Usuario o PIN incorrectos";
    public static final String MENSAJE_CUENTA_BLOQUEADA =
            "Cuenta bloqueada temporalmente tras 5 intentos fallidos. Intente nuevamente en 15 minutos";

    public static final int MAX_INTENTOS_FALLIDOS = 5;
    public static final int MINUTOS_BLOQUEO = 15;
    public static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final Pattern PATRON_PIN = Pattern.compile("^\\d{4}$");

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final TurnoRepository turnoRepository;
    private final TerminalRepository terminalRepository;
    private final SesionMozoRepository sesionMozoRepository;

    private final Map<String, String> pinHashesPorUsuario = new ConcurrentHashMap<>();
    private final Map<String, Integer> intentosFallidosPorUsuario = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> bloqueoHastaPorUsuario = new ConcurrentHashMap<>();

    @Autowired
    public AuthService(UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       TurnoRepository turnoRepository,
                       TerminalRepository terminalRepository,
                       SesionMozoRepository sesionMozoRepository) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.turnoRepository = turnoRepository;
        this.terminalRepository = terminalRepository;
        this.sesionMozoRepository = sesionMozoRepository;
    }

    public AuthService(UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this(usuarioRepository, passwordEncoder, jwtUtil, null, null, null);
    }

    public LoginResponse autenticar(LoginRequest request) {
        String username = request.getUsuario() != null ? request.getUsuario().trim() : "";
        verificarCuentaNoBloqueada(username);

        Optional<Usuario> optUsuario = usuarioRepository.findByUsername(username);
        if (optUsuario.isEmpty()) {
            throw new BadCredentialsException(MENSAJE_CREDENCIALES_INVALIDAS);
        }

        Usuario u = optUsuario.get();
        if (estaBloqueado(u.getUsername())) {
            throw new CuentaBloqueadaException(MENSAJE_CUENTA_BLOQUEADA);
        }

        if (!passwordEncoder.matches(request.getClave(), u.getClaveHash())) {
            registrarIntentoFallido(u);
            throw new BadCredentialsException(MENSAJE_CREDENCIALES_INVALIDAS);
        }

        limpiarIntentosUsuario(u);
        return construirRespuestaLogin(u, request.getTerminalCodigo());
    }

    public LoginResponse autenticarPorPin(PinLoginRequest request) {
        String username = request.getUsuario() != null ? request.getUsuario().trim() : "";
        String pin = request.getPin() != null ? request.getPin().trim() : "";

        if (!PATRON_PIN.matcher(pin).matches()) {
            throw new IllegalArgumentException("El PIN debe contener exactamente 4 dígitos numéricos");
        }

        verificarCuentaNoBloqueada(username);

        Optional<Usuario> optUsuario = usuarioRepository.findByUsername(username);
        if (optUsuario.isEmpty()) {
            throw new BadCredentialsException(MENSAJE_PIN_INVALIDO);
        }

        Usuario u = optUsuario.get();
        if (estaBloqueado(u.getUsername())) {
            throw new CuentaBloqueadaException(MENSAJE_CUENTA_BLOQUEADA);
        }

        String hashPin = obtenerHashPinDeUsuario(u);
        if (hashPin == null || !passwordEncoder.matches(pin, hashPin)) {
            registrarIntentoFallido(u);
            throw new BadCredentialsException(MENSAJE_PIN_INVALIDO);
        }

        limpiarIntentosUsuario(u);
        return construirRespuestaLogin(u, request.getTerminalCodigo());
    }

    public Map<String, Object> obtenerPerfilActual(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new BadCredentialsException("No autenticado");
        }

        String subject = authentication.getName();
        Integer usuarioId = null;
        try {
            usuarioId = Integer.valueOf(subject);
        } catch (NumberFormatException ignored) {
            // Continúa buscando por username si el subject no es numérico
        }

        Optional<Usuario> optUsuario;
        if (usuarioId != null) {
            optUsuario = usuarioRepository.findById(usuarioId);
        } else {
            optUsuario = usuarioRepository.findByUsername(subject);
        }

        if (optUsuario.isEmpty()) {
            throw new BadCredentialsException("Usuario no encontrado");
        }

        Usuario u = optUsuario.get();
        String rolNombre = u.getRol().getNombre();

        Terminal terminalAsignada = null;
        Turno turnoAsignado = obtenerTurnoActual();

        Integer sesionIdClaim = null;
        String terminalCodigoClaim = null;
        if (authentication.getDetails() instanceof io.jsonwebtoken.Claims claims) {
            sesionIdClaim = claims.get("sesion_id", Integer.class);
            terminalCodigoClaim = claims.get("terminal_codigo", String.class);
        }

        if (sesionIdClaim != null && sesionMozoRepository != null) {
            Optional<SesionMozo> optPorId = sesionMozoRepository.findById(sesionIdClaim);
            if (optPorId.isPresent()) {
                terminalAsignada = optPorId.get().getTerminal();
                if (optPorId.get().getTurno() != null) {
                    turnoAsignado = optPorId.get().getTurno();
                }
            }
        }

        if (terminalAsignada == null && terminalCodigoClaim != null && !terminalCodigoClaim.isBlank()) {
            if (sesionMozoRepository != null) {
                List<SesionMozo> activas = sesionMozoRepository.findByUsuarioIdAndFinIsNull(u.getId());
                for (SesionMozo s : activas) {
                    if (s.getTerminal() != null && terminalCodigoClaim.equals(s.getTerminal().getCodigo())) {
                        terminalAsignada = s.getTerminal();
                        if (s.getTurno() != null) {
                            turnoAsignado = s.getTurno();
                        }
                        break;
                    }
                }
            }
            if (terminalAsignada == null && terminalRepository != null) {
                terminalAsignada = terminalRepository.findByCodigo(terminalCodigoClaim).orElse(null);
            }
        }

        if (terminalAsignada == null
                && sesionIdClaim == null
                && (terminalCodigoClaim == null || terminalCodigoClaim.isBlank())
                && sesionMozoRepository != null) {
            Optional<SesionMozo> optSesion = sesionMozoRepository
                    .findFirstByUsuarioIdAndFinIsNullOrderByInicioDesc(u.getId());
            if (optSesion.isPresent()) {
                terminalAsignada = optSesion.get().getTerminal();
                if (optSesion.get().getTurno() != null) {
                    turnoAsignado = optSesion.get().getTurno();
                }
            }
        }

        TurnoDto turnoDto = TurnoDto.desdeEntidad(turnoAsignado);
        TerminalDto terminalDto = TerminalDto.desdeEntidad(terminalAsignada);
        String nombreVisible = calcularNombreVisible(u.getUsername(), rolNombre);

        UsuarioDto usuarioDto = new UsuarioDto(
                u.getId(),
                u.getUsername(),
                nombreVisible,
                rolNombre,
                turnoDto,
                terminalDto
        );

        String fechaHoraServidor = obtenerFechaHoraServidor();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("usuario_id", authentication.getName());
        respuesta.put("roles", authentication.getAuthorities());
        respuesta.put("usuario", usuarioDto);
        respuesta.put("turno", turnoDto);
        respuesta.put("terminal", terminalDto);
        respuesta.put("fecha_hora_servidor", fechaHoraServidor);

        return respuesta;
    }

    public Turno obtenerTurnoActual() {
        if (turnoRepository == null) {
            return null;
        }
        List<Turno> activos = turnoRepository.findByActivoTrue();
        if (activos.isEmpty()) {
            return null;
        }
        LocalTime ahora = LocalTime.now(ZONA_LIMA);
        for (Turno t : activos) {
            if (t.getHoraInicio() != null && t.getHoraFin() != null) {
                if (t.getHoraInicio().isBefore(t.getHoraFin())) {
                    if (!ahora.isBefore(t.getHoraInicio()) && ahora.isBefore(t.getHoraFin())) {
                        return t;
                    }
                } else {
                    if (!ahora.isBefore(t.getHoraInicio()) || ahora.isBefore(t.getHoraFin())) {
                        return t;
                    }
                }
            }
        }
        return activos.get(0);
    }

    public static String calcularNombreVisible(String username, String rol) {
        if (username == null || username.isBlank()) {
            return "Usuario";
        }
        switch (username.toLowerCase(Locale.ROOT)) {
            case "mozo_01":
                return "Mozo Salón (Piso 1)";
            case "mozo_02":
                return "Mozo Salón (Piso 2)";
            case "admin_casablanca":
                return "Administrador Casa Blanca";
            case "admin_test":
                return "Administrador Test";
            case "cajero_01":
                return "Cajero 01";
            case "cocinero_01":
                return "Cocinero 01";
            default:
                String[] parts = username.split("[._-]+");
                StringBuilder sb = new StringBuilder();
                for (String part : parts) {
                    if (!part.isBlank()) {
                        if (sb.length() > 0) {
                            sb.append(" ");
                        }
                        sb.append(Character.toUpperCase(part.charAt(0)));
                        if (part.length() > 1) {
                            sb.append(part.substring(1));
                        }
                    }
                }
                return sb.length() > 0 ? sb.toString() : username;
        }
    }

    public static String obtenerFechaHoraServidor() {
        return OffsetDateTime.now(ZONA_LIMA).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    public void registrarPin(String username, String pinPlano) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("El usuario es obligatorio para registrar PIN");
        }
        if (pinPlano == null || !PATRON_PIN.matcher(pinPlano.trim()).matches()) {
            throw new IllegalArgumentException("El PIN debe contener exactamente 4 dígitos numéricos");
        }
        String key = normalizarUsuario(username);
        String encodedPin = passwordEncoder.encode(pinPlano.trim());
        pinHashesPorUsuario.put(key, encodedPin);

        usuarioRepository.findByUsername(username).ifPresent(u -> {
            u.setPinHash(encodedPin);
            usuarioRepository.save(u);
        });
    }

    public void cerrarSesion(String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7).trim();
            cerrarSesionMozoDeToken(token);
            jwtUtil.revocarToken(token);
        }
    }

    private void cerrarSesionMozoDeToken(String token) {
        if (sesionMozoRepository == null || token == null || token.isBlank()) {
            return;
        }
        try {
            io.jsonwebtoken.Claims claims = jwtUtil.extraerClaims(token);
            if (claims == null) {
                return;
            }
            OffsetDateTime ahora = OffsetDateTime.now(ZONA_LIMA);
            Integer sesionId = claims.get("sesion_id", Integer.class);
            if (sesionId != null) {
                Optional<SesionMozo> opt = sesionMozoRepository.findById(sesionId);
                if (opt.isPresent() && opt.get().getFin() == null) {
                    SesionMozo s = opt.get();
                    s.setFin(ahora);
                    sesionMozoRepository.save(s);
                    return;
                }
            }
            String subject = claims.getSubject();
            if (subject == null) {
                return;
            }
            Integer usuarioId = Integer.valueOf(subject);
            String terminalCodigo = claims.get("terminal_codigo", String.class);
            List<SesionMozo> activas = sesionMozoRepository.findByUsuarioIdAndFinIsNull(usuarioId);
            for (SesionMozo s : activas) {
                if (terminalCodigo == null
                        || (s.getTerminal() != null && terminalCodigo.equals(s.getTerminal().getCodigo()))) {
                    s.setFin(ahora);
                    sesionMozoRepository.save(s);
                }
            }
        } catch (Exception ignored) {
            // Si el token no tiene formato JWT válido en un test unitario, continúa con la revocación
        }
    }

    public boolean estaBloqueado(String username) {
        String key = normalizarUsuario(username);
        LocalDateTime hasta = bloqueoHastaPorUsuario.get(key);
        if (hasta != null) {
            if (LocalDateTime.now().isAfter(hasta)) {
                bloqueoHastaPorUsuario.remove(key);
                intentosFallidosPorUsuario.remove(key);
                usuarioRepository.findByUsername(username).ifPresent(u -> {
                    u.setBloqueadoHasta(null);
                    u.setIntentosFallidos(0);
                    usuarioRepository.save(u);
                });
                return false;
            }
            return true;
        }

        Optional<Usuario> opt = usuarioRepository.findByUsername(username);
        if (opt.isPresent()) {
            Usuario u = opt.get();
            if (u.getBloqueadoHasta() != null) {
                if (LocalDateTime.now().isAfter(u.getBloqueadoHasta())) {
                    u.setBloqueadoHasta(null);
                    u.setIntentosFallidos(0);
                    usuarioRepository.save(u);
                    return false;
                }
                bloqueoHastaPorUsuario.put(key, u.getBloqueadoHasta());
                return true;
            }
        }
        return false;
    }

    public int obtenerIntentosFallidos(String username) {
        Integer mem = intentosFallidosPorUsuario.get(normalizarUsuario(username));
        if (mem != null) {
            return mem;
        }
        return usuarioRepository.findByUsername(username)
                .map(Usuario::getIntentosFallidos)
                .orElse(0);
    }

    public void limpiarBloqueos() {
        intentosFallidosPorUsuario.clear();
        bloqueoHastaPorUsuario.clear();
        if (usuarioRepository != null) {
            for (Usuario u : usuarioRepository.findAll()) {
                if (u.getBloqueadoHasta() != null || u.getIntentosFallidos() > 0) {
                    u.setBloqueadoHasta(null);
                    u.setIntentosFallidos(0);
                    usuarioRepository.save(u);
                }
            }
        }
    }

    private void verificarCuentaNoBloqueada(String username) {
        if (estaBloqueado(username)) {
            throw new CuentaBloqueadaException(MENSAJE_CUENTA_BLOQUEADA);
        }
    }

    private void registrarIntentoFallido(Usuario usuario) {
        if (usuario == null) {
            return;
        }
        String key = normalizarUsuario(usuario.getUsername());
        int nuevosIntentos = intentosFallidosPorUsuario.getOrDefault(key, usuario.getIntentosFallidos()) + 1;
        intentosFallidosPorUsuario.put(key, nuevosIntentos);
        usuario.setIntentosFallidos(nuevosIntentos);

        if (nuevosIntentos >= MAX_INTENTOS_FALLIDOS) {
            LocalDateTime hasta = LocalDateTime.now().plusMinutes(MINUTOS_BLOQUEO);
            bloqueoHastaPorUsuario.put(key, hasta);
            usuario.setBloqueadoHasta(hasta);
        }
        usuarioRepository.save(usuario);
    }

    private void limpiarIntentosUsuario(Usuario usuario) {
        if (usuario == null) {
            return;
        }
        String key = normalizarUsuario(usuario.getUsername());
        intentosFallidosPorUsuario.remove(key);
        bloqueoHastaPorUsuario.remove(key);
        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(null);
        usuarioRepository.save(usuario);
    }

    private String obtenerHashPinDeUsuario(Usuario usuario) {
        String key = normalizarUsuario(usuario.getUsername());
        String registrado = pinHashesPorUsuario.get(key);
        if (registrado != null) {
            return registrado;
        }
        if (usuario.getPinHash() != null && !usuario.getPinHash().isBlank()) {
            return usuario.getPinHash();
        }
        return null;
    }

    private LoginResponse construirRespuestaLogin(Usuario u, String terminalCodigo) {
        String rolNombre = u.getRol().getNombre();
        String token = jwtUtil.generarToken(u.getId(), u.getUsername(), rolNombre);

        Terminal terminalAsignada = null;
        Turno turnoAsignado = obtenerTurnoActual();
        Integer sesionIdCreada = null;

        if (terminalCodigo != null && !terminalCodigo.isBlank()) {
            if (terminalRepository != null) {
                Terminal term = terminalRepository.findByCodigo(terminalCodigo.trim())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Terminal inválida o no registrada: " + terminalCodigo
                        ));
                if (!Boolean.TRUE.equals(term.getActivo())) {
                    throw new IllegalArgumentException("Terminal inactiva: " + terminalCodigo);
                }
                terminalAsignada = term;

                if (sesionMozoRepository != null) {
                    OffsetDateTime ahora = OffsetDateTime.now(ZONA_LIMA);
                    List<SesionMozo> activas = sesionMozoRepository.findByUsuarioIdAndFinIsNull(u.getId());
                    for (SesionMozo s : activas) {
                        if (s.getTerminal() != null
                                && term.getId() != null
                                && term.getId().equals(s.getTerminal().getId())) {
                            s.setFin(ahora);
                            sesionMozoRepository.save(s);
                        }
                    }
                    SesionMozo nueva = new SesionMozo(u, term, turnoAsignado, ahora);
                    sesionMozoRepository.save(nueva);
                    sesionIdCreada = nueva.getId();
                }
            }
        } else if (sesionMozoRepository != null) {
            Optional<SesionMozo> optSesion = sesionMozoRepository
                    .findFirstByUsuarioIdAndFinIsNullOrderByInicioDesc(u.getId());
            if (optSesion.isPresent()) {
                terminalAsignada = optSesion.get().getTerminal();
                sesionIdCreada = optSesion.get().getId();
                if (optSesion.get().getTurno() != null) {
                    turnoAsignado = optSesion.get().getTurno();
                }
            }
        }

        if (sesionIdCreada != null) {
            String codigoTerminalToken = terminalAsignada != null ? terminalAsignada.getCodigo() : null;
            String tokenConSesion = jwtUtil.generarTokenConSesion(
                    u.getId(), u.getUsername(), rolNombre, sesionIdCreada, codigoTerminalToken);
            if (tokenConSesion != null) {
                token = tokenConSesion;
            }
        }

        TurnoDto turnoDto = TurnoDto.desdeEntidad(turnoAsignado);
        TerminalDto terminalDto = TerminalDto.desdeEntidad(terminalAsignada);
        String nombreVisible = calcularNombreVisible(u.getUsername(), rolNombre);

        UsuarioDto usuarioDto = new UsuarioDto(
                u.getId(),
                u.getUsername(),
                nombreVisible,
                rolNombre,
                turnoDto,
                terminalDto
        );

        String fechaHoraServidor = obtenerFechaHoraServidor();
        return new LoginResponse(token, usuarioDto, fechaHoraServidor);
    }

    private String normalizarUsuario(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
