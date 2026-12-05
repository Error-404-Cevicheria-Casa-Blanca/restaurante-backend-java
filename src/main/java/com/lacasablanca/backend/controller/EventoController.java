package com.lacasablanca.backend.controller;

import com.lacasablanca.backend.dto.EventoDto;
import com.lacasablanca.backend.service.EventoService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/eventos")
public class EventoController {

    private final EventoService eventoService;

    public EventoController(EventoService eventoService) {
        this.eventoService = eventoService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CAJERO')")
    public ResponseEntity<List<EventoDto>> listarEventos(
            @RequestParam(name = "desde_id", defaultValue = "0") int desdeId,
            @RequestParam(name = "limit", defaultValue = "100") int limit) {
        return ResponseEntity.ok(eventoService.listarEventosDesde(desdeId, limit));
    }
}
