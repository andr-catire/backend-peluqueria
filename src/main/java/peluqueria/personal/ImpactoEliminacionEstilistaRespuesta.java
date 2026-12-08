package peluqueria.personal;

import java.util.List;

/** Resumen de impacto previo a eliminar definitivamente un estilista. */
public record ImpactoEliminacionEstilistaRespuesta(
        Long id,
        String nombre,
        long citasPendientes,
        List<String> serviciosSinEstilistas) {
}
