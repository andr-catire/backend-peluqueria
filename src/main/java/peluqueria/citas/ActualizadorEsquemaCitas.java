package peluqueria.citas;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ajusta la restricción CHECK de {@code citas.estado} para que incluya {@code NO_ASISTIO}.
 *
 * <p>{@code hibernate.ddl-auto=update} no modifica restricciones CHECK ya existentes, así que en
 * una base creada antes de añadir el estado la inserción fallaría. Solo actúa cuando la restricción
 * existe y no contempla el valor nuevo; en el resto de casos no toca el esquema.
 *
 * <p>Se ejecuta al terminar de crear los beans, antes de que el servidor empiece a atender
 * peticiones. Si hay que modificarla y falla, la aplicación no arranca: es preferible a aceptar
 * peticiones que luego romperían al guardar una cita no asistida.
 */
@Component
public class ActualizadorEsquemaCitas implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(ActualizadorEsquemaCitas.class);
    private static final String NOMBRE_RESTRICCION = "ck_citas_estado";

    private final DataSource dataSource;

    public ActualizadorEsquemaCitas(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void afterSingletonsInstantiated() {
        actualizarRestriccionEstado();
    }

    void actualizarRestriccionEstado() {
        if (!esPostgreSql()) {
            return;
        }

        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        List<String> definiciones = jdbc.queryForList(
                """
                SELECT pg_get_constraintdef(c.oid)
                FROM pg_constraint c
                JOIN pg_class t ON t.oid = c.conrelid
                WHERE c.conname = ? AND t.relname = 'citas'
                """,
                String.class, NOMBRE_RESTRICCION);

        if (definiciones.isEmpty()) {
            // No hay restricción: PostgreSQL no valida el estado y no hay nada que ajustar.
            return;
        }
        if (definiciones.getFirst().contains("NO_ASISTIO")) {
            return;
        }

        log.info("Actualizando {} para incluir NO_ASISTIO", NOMBRE_RESTRICCION);
        jdbc.execute("ALTER TABLE citas DROP CONSTRAINT " + NOMBRE_RESTRICCION);
        jdbc.execute("""
                ALTER TABLE citas ADD CONSTRAINT ck_citas_estado
                CHECK (estado IN ('PENDIENTE', 'CONFIRMADA', 'COMPLETADA', 'NO_ASISTIO', 'CANCELADA'))
                """);
        log.info("Restricción {} actualizada", NOMBRE_RESTRICCION);
    }

    private boolean esPostgreSql() {
        try (Connection conexion = dataSource.getConnection()) {
            return "PostgreSQL".equalsIgnoreCase(conexion.getMetaData().getDatabaseProductName());
        } catch (SQLException excepcion) {
            throw new IllegalStateException(
                    "No se pudo comprobar el motor de base de datos al ajustar el esquema.", excepcion);
        }
    }
}
