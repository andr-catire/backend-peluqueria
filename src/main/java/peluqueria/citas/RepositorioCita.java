package peluqueria.citas;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RepositorioCita extends JpaRepository<Cita, Long> {

    /**
     * Trae una cita con su agenda, estilista, cliente y servicio en una sola consulta.
     * Se usa al reprogramar para no disparar consultas perezosas adicionales.
     */
    @EntityGraph(attributePaths = {"agenda", "agenda.estilista", "cliente", "servicio"})
    @Query("SELECT c FROM Cita c WHERE c.id = :id")
    Optional<Cita> buscarDetallePorId(@Param("id") Long id);


    @Query("""
            SELECT c FROM Cita c
            JOIN c.agenda a
            WHERE a.estilista.id = :estilistaId
              AND a.fecha = :fecha
              AND c.estado <> :cancelada
            ORDER BY c.horaInicio ASC
            """)
    List<Cita> buscarPorEstilistaYFecha(
            @Param("estilistaId") Long estilistaId,
            @Param("fecha") LocalDate fecha,
            @Param("cancelada") EstadoCita cancelada);

    @Query("""
            SELECT c FROM Cita c
            JOIN c.agenda a
            WHERE c.cliente.id = :clienteId
              AND a.fecha = :fecha
              AND c.estado <> :cancelada
            ORDER BY c.horaInicio ASC
            """)
    List<Cita> buscarPorClienteYFecha(
            @Param("clienteId") Long clienteId,
            @Param("fecha") LocalDate fecha,
            @Param("cancelada") EstadoCita cancelada);

    @Query("""
            SELECT c FROM Cita c
            JOIN FETCH c.agenda a
            JOIN FETCH a.estilista e
            JOIN FETCH c.cliente cl
            JOIN FETCH c.servicio s
            WHERE c.cliente.id = :clienteId
            ORDER BY a.fecha DESC, c.horaInicio DESC
            """)
    List<Cita> buscarPorCliente(@Param("clienteId") Long clienteId);

    /** Citas de un solo día para toda la peluquería (vista Día del administrador). */
    @Query("""
            SELECT c FROM Cita c
            JOIN FETCH c.agenda a
            JOIN FETCH a.estilista e
            JOIN FETCH c.cliente cl
            JOIN FETCH c.servicio s
            WHERE a.fecha = :fecha
              AND c.estado <> :cancelada
            ORDER BY e.nombre ASC, c.horaInicio ASC
            """)
    List<Cita> buscarDelDia(
            @Param("fecha") LocalDate fecha,
            @Param("cancelada") EstadoCita cancelada);

    /** Citas de un solo día para un estilista concreto (vista Día del personal). */
    @Query("""
            SELECT c FROM Cita c
            JOIN FETCH c.agenda a
            JOIN FETCH a.estilista e
            JOIN FETCH c.cliente cl
            JOIN FETCH c.servicio s
            WHERE a.estilista.id = :estilistaId
              AND a.fecha = :fecha
              AND c.estado <> :cancelada
            ORDER BY c.horaInicio ASC
            """)
    List<Cita> buscarDelDiaPorEstilista(
            @Param("estilistaId") Long estilistaId,
            @Param("fecha") LocalDate fecha,
            @Param("cancelada") EstadoCita cancelada);

    @Query("""
            SELECT c FROM Cita c
            JOIN FETCH c.agenda a
            JOIN FETCH a.estilista e
            JOIN FETCH c.cliente cl
            JOIN FETCH c.servicio s
            WHERE a.fecha BETWEEN :desde AND :hasta
              AND c.estado <> :cancelada
            ORDER BY a.fecha ASC, c.horaInicio ASC
            """)
    List<Cita> buscarSemanal(
            @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta,
            @Param("cancelada") EstadoCita cancelada);

    @Query("""
            SELECT c FROM Cita c
            JOIN FETCH c.agenda a
            JOIN FETCH a.estilista e
            JOIN FETCH c.cliente cl
            JOIN FETCH c.servicio s
            WHERE a.estilista.id = :estilistaId
              AND a.fecha BETWEEN :desde AND :hasta
              AND c.estado <> :cancelada
            ORDER BY a.fecha ASC, c.horaInicio ASC
            """)
    List<Cita> buscarSemanalPorEstilista(
            @Param("estilistaId") Long estilistaId,
            @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta,
            @Param("cancelada") EstadoCita cancelada);

    /** Citas pendientes o confirmadas cuya hora de fin ya pasó y esperan verificación del admin. */
    @Query("""
            SELECT c FROM Cita c
            JOIN FETCH c.agenda a
            JOIN FETCH a.estilista e
            JOIN FETCH c.cliente cl
            JOIN FETCH c.servicio s
            WHERE c.estado IN :estados
              AND (a.fecha < :hoy OR (a.fecha = :hoy AND c.horaFin <= :ahora))
            ORDER BY a.fecha DESC, c.horaFin DESC
            """)
    List<Cita> buscarPendientesDeVerificacion(
            @Param("hoy") LocalDate hoy,
            @Param("ahora") LocalTime ahora,
            @Param("estados") List<EstadoCita> estados);
}
