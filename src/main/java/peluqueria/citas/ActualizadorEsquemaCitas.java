package peluqueria.citas;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Asegura que la restricción CHECK de {@code citas.estado} en PostgreSQL incluya {@code NO_ASISTIO},
 * ya que {@code hibernate.ddl-auto=update} no modifica restricciones CHECK existentes.
 */
@Component
public class ActualizadorEsquemaCitas {

    private static final Logger log = LoggerFactory.getLogger(ActualizadorEsquemaCitas.class);

    private final DataSource dataSource;

    public ActualizadorEsquemaCitas(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void actualizarRestriccionEstado() {
        try {
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            jdbc.execute("ALTER TABLE citas DROP CONSTRAINT IF EXISTS ck_citas_estado");
            jdbc.execute("""
                    ALTER TABLE citas ADD CONSTRAINT ck_citas_estado
                    CHECK (estado IN ('PENDIENTE', 'CONFIRMADA', 'COMPLETADA', 'NO_ASISTIO', 'CANCELADA'))
                    """);
        } catch (Exception ex) {
            log.debug("No se actualizó ck_citas_estado (entorno no PostgreSQL o sin tabla): {}", ex.getMessage());
        }
    }
}
