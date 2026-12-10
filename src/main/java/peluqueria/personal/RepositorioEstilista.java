package peluqueria.personal;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import peluqueria.citas.EstadoCita;
import peluqueria.servicios.Servicio;

/**
 * Acceso a datos de estilistas.
 *
 * <p>Las consultas sobre citas, agendas y asistencias se escriben en JPQL sobre las entidades
 * (no SQL nativo contra sus tablas): la relación entre entidades es la excepción documentada de
 * la táctica de módulos. La única consulta nativa es la tabla de unión {@code personal_servicios},
 * que no tiene entidad propia.
 */
public interface RepositorioEstilista extends JpaRepository<Estilista, Long> {

    @EntityGraph(attributePaths = "servicios")
    List<Estilista> findByActivoTrueOrderByNombreAsc();

    /** Servicios que atiende un estilista, ordenados por nombre. */
    @Query("SELECT s FROM Estilista e JOIN e.servicios s WHERE e.id = :id ORDER BY s.nombre")
    List<Servicio> buscarServicios(@Param("id") Long id);

    /**
     * Estilistas activos que ofrecen un servicio, ordenados por nombre. JPQL sobre la entidad
     * {@code Estilista}; la herencia con {@code Usuario} es la excepción documentada.
     */
    @Query("""
            SELECT e FROM Estilista e
            JOIN e.servicios s
            WHERE s.id = :idServicio
              AND e.activo = true
            ORDER BY e.nombre
            """)
    List<Estilista> buscarPorServicio(@Param("idServicio") Long idServicio);

    /** Citas en esos estados desde la fecha indicada para el estilista. */
    @Query("""
            SELECT COUNT(c) FROM Cita c
            WHERE c.agenda.estilista.id = :id
              AND c.estado IN :estados
              AND c.agenda.fecha >= :fecha
            """)
    long contarCitasPendientes(
            @Param("id") Long id,
            @Param("estados") Collection<EstadoCita> estados,
            @Param("fecha") LocalDate fecha);

    /** Total de citas del estilista, incluidas las del historial. */
    @Query("SELECT COUNT(c) FROM Cita c WHERE c.agenda.estilista.id = :id")
    long contarCitasTotales(@Param("id") Long id);

    /**
     * Nombres de los servicios activos que ofrece este estilista y que no tienen ningún otro
     * estilista activo asignado.
     */
    @Query("""
            SELECT s.nombre FROM Estilista e
            JOIN e.servicios s
            WHERE e.id = :id
              AND s.activo = true
              AND NOT EXISTS (
                  SELECT 1 FROM Estilista e2 JOIN e2.servicios s2
                  WHERE s2.id = s.id AND e2.id <> :id AND e2.activo = true
              )
            ORDER BY s.nombre ASC
            """)
    List<String> buscarServiciosQueQuedarianSinEstilistas(@Param("id") Long id);

    /** Elimina las citas de las agendas del estilista. */
    @Modifying
    @Query("""
            DELETE FROM Cita c
            WHERE c.agenda.id IN (SELECT a.id FROM Agenda a WHERE a.estilista.id = :id)
            """)
    int eliminarCitasPorEstilista(@Param("id") Long id);

    /** Elimina las agendas del estilista. */
    @Modifying
    @Query("DELETE FROM Agenda a WHERE a.estilista.id = :id")
    void eliminarAgendasPorEstilista(@Param("id") Long id);

    /** Elimina las asistencias del estilista. */
    @Modifying
    @Query("DELETE FROM Asistencia a WHERE a.personal.id = :id")
    void eliminarAsistenciasPorEstilista(@Param("id") Long id);

    /** Tabla de unión sin entidad propia: única consulta nativa permitida. */
    @Modifying
    @Query(value = "DELETE FROM personal_servicios WHERE personal_id = :id", nativeQuery = true)
    void desvincularDeServicios(@Param("id") Long id);
}
