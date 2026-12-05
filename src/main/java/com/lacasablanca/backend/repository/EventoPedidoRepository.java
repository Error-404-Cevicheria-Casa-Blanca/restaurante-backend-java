package com.lacasablanca.backend.repository;

import com.lacasablanca.backend.model.EventoPedido;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventoPedidoRepository extends JpaRepository<EventoPedido, Integer> {
    List<EventoPedido> findByPedidoIdOrderByFechaAsc(Integer pedidoId);

    @Query("SELECT e FROM EventoPedido e "
            + "JOIN FETCH e.pedido p "
            + "LEFT JOIN FETCH p.mesa "
            + "LEFT JOIN FETCH e.usuario "
            + "WHERE e.id > :desdeId "
            + "ORDER BY e.id ASC")
    List<EventoPedido> findIncrementalDesde(@Param("desdeId") Integer desdeId, Pageable pageable);
}
