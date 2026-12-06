package peluqueria.servicios;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a datos de servicios. Lo usa GestorServicios. */
public interface RepositorioServicio extends JpaRepository<Servicio, Long> {

    Optional<Servicio> findByNombreIgnoreCase(String nombre);

    List<Servicio> findByActivoTrueOrderByNombreAsc();

    /**
     * ¿Hay citas registradas con ese servicio? Un servicio con citas no se puede eliminar
     * definitivamente porque {@code Cita.servicio} es una clave foránea obligatoria.
     */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM citas WHERE servicio_id = :id)", nativeQuery = true)
    boolean tieneCitas(@Param("id") Long id);

    /** Quita el servicio de la lista de servicios de todos los estilistas antes de borrarlo. */
    @Modifying
    @Query(value = "DELETE FROM personal_servicios WHERE servicio_id = :id", nativeQuery = true)
    void desvincularDeEstilistas(@Param("id") Long id);
}
