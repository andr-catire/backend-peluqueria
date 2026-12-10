package peluqueria.personal;

import java.util.List;

/**
 * Resumen del impacto previo a eliminar definitivamente a un estilista.
 *
 * <p>{@code citasPendientes} son las citas futuras que habría que reorganizar; {@code citasTotales}
 * es todo el historial de citas que se borrará con el empleado.
 */
public record ImpactoEliminacionEstilistaRespuesta(
        Long id,
        String nombre,
        long citasPendientes,
        long citasTotales,
        List<String> serviciosSinEstilistas) {
}
