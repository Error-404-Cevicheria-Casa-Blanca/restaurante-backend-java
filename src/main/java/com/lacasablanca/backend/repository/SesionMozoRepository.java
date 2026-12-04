package com.lacasablanca.backend.repository;

import com.lacasablanca.backend.model.SesionMozo;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SesionMozoRepository extends JpaRepository<SesionMozo, Integer> {

    @Override
    @EntityGraph(attributePaths = {"terminal", "turno"})
    Optional<SesionMozo> findById(Integer id);

    @EntityGraph(attributePaths = {"terminal", "turno"})
    Optional<SesionMozo> findFirstByUsuarioIdAndFinIsNullOrderByInicioDesc(Integer usuarioId);

    @EntityGraph(attributePaths = {"terminal", "turno"})
    List<SesionMozo> findByUsuarioIdAndFinIsNull(Integer usuarioId);

    @EntityGraph(attributePaths = {"terminal", "turno"})
    List<SesionMozo> findByTerminalIdAndFinIsNull(Integer terminalId);
}
