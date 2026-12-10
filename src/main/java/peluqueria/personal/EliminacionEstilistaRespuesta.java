package peluqueria.personal;

import java.util.List;

/** Resultado de eliminar definitivamente a un estilista de la base de datos. */
public record EliminacionEstilistaRespuesta(
        Long id,
        String nombre,
        long citasEliminadas,
        List<String> serviciosSinEstilistas) {
}
