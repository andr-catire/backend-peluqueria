package peluqueria.produccion;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Consultas de agregación y persistencia de la producción diaria. */
public interface RepositorioProduccion extends JpaRepository<Produccion, Long> {

    boolean existsByCitaId(Long citaId);

    @Query("""
            SELECT COUNT(DISTINCT p.citaId), COUNT(p), COALESCE(SUM(p.precioFinal), 0)
            FROM Produccion p
            WHERE p.fechaRealizacion >= :desde AND p.fechaRealizacion < :hasta
            """)
    List<Object[]> resumirTotales(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta);

    @Query("""
            SELECT p.servicioId, p.servicioNombre, COUNT(p), COUNT(DISTINCT p.citaId), COALESCE(SUM(p.precioFinal), 0)
            FROM Produccion p
            WHERE p.fechaRealizacion >= :desde AND p.fechaRealizacion < :hasta
            GROUP BY p.servicioId, p.servicioNombre
            ORDER BY COALESCE(SUM(p.precioFinal), 0) DESC, p.servicioNombre ASC
            """)
    List<Object[]> resumirPorServicio(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta);
}
