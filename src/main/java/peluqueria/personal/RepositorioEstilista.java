package peluqueria.personal;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import peluqueria.servicios.Servicio;

/** Acceso a datos de estilistas. */
public interface RepositorioEstilista extends JpaRepository<Estilista, Long> {

    @EntityGraph(attributePaths = "servicios")
    List<Estilista> findByActivoTrueOrderByNombreAsc();

    /** Citas pendientes o confirmadas desde la fecha indicada: impiden desactivar al estilista. */
    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM citas c
                JOIN agendas a ON a.id = c.agenda_id
                WHERE a.estilista_id = :id
                  AND c.estado IN ('PENDIENTE', 'CONFIRMADA')
                  AND a.fecha >= :fecha
            )
            """, nativeQuery = true)
    boolean tieneCitasFuturasActivas(@Param("id") Long id, @Param("fecha") LocalDate fecha);

    /** Servicios que atiende un estilista, ordenados por nombre. */
    @Query("SELECT s FROM Estilista e JOIN e.servicios s WHERE e.id = :id ORDER BY s.nombre")
    List<Servicio> buscarServicios(@Param("id") Long id);

    /** Estilistas activos que ofrecen un servicio específico. */
    @Query(value = """
            SELECT u.id, u.nombre, u.email
            FROM usuarios u
            JOIN personal p ON p.id = u.id
            JOIN personal_servicios ps ON ps.personal_id = p.id
            WHERE ps.servicio_id = :idServicio
              AND u.activo = true
            ORDER BY u.nombre
            """, nativeQuery = true)
    List<Object[]> buscarPorServicio(@Param("idServicio") Long idServicio);

    /** Cantidad de citas pendientes o confirmadas desde la fecha indicada para un estilista. */
    @Query(value = """
            SELECT COUNT(*)
            FROM citas c
            JOIN agendas a ON a.id = c.agenda_id
            WHERE a.estilista_id = :id
              AND c.estado IN ('PENDIENTE', 'CONFIRMADA')
              AND a.fecha >= :fecha
            """, nativeQuery = true)
    long contarCitasPendientes(@Param("id") Long id, @Param("fecha") LocalDate fecha);

    /**
     * Nombres de los servicios activos que ofrece este estilista y que no tienen ningún otro
     * estilista activo asignado.
     */
    @Query(value = """
            SELECT s.nombre
            FROM servicios s
            JOIN personal_servicios ps ON ps.servicio_id = s.id
            WHERE ps.personal_id = :id
              AND s.activo = true
              AND NOT EXISTS (
                  SELECT 1
                  FROM personal_servicios ps2
                  JOIN usuarios u2 ON u2.id = ps2.personal_id
                  WHERE ps2.servicio_id = s.id
                    AND ps2.personal_id <> :id
                    AND u2.activo = true
              )
            ORDER BY s.nombre ASC
            """, nativeQuery = true)
    List<String> buscarServiciosQueQuedarianSinEstilistas(@Param("id") Long id);

    /** Elimina todas las citas asociadas a las agendas del estilista. */
    @Modifying
    @Query(value = """
            DELETE FROM citas
            WHERE agenda_id IN (SELECT id FROM agendas WHERE estilista_id = :id)
            """, nativeQuery = true)
    int eliminarCitasPorEstilista(@Param("id") Long id);

    /** Elimina todas las agendas del estilista. */
    @Modifying
    @Query(value = "DELETE FROM agendas WHERE estilista_id = :id", nativeQuery = true)
    void eliminarAgendasPorEstilista(@Param("id") Long id);

    /** Elimina todos los registros de asistencia del estilista. */
    @Modifying
    @Query(value = "DELETE FROM asistencias WHERE personal_id = :id", nativeQuery = true)
    void eliminarAsistenciasPorEstilista(@Param("id") Long id);

    /** Desvincula al estilista de todos los servicios que ofrece. */
    @Modifying
    @Query(value = "DELETE FROM personal_servicios WHERE personal_id = :id", nativeQuery = true)
    void desvincularDeServicios(@Param("id") Long id);
}
