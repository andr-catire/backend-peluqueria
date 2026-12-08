package peluqueria.produccion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Resumen agregado de la producción en un periodo (Hoy, Semana, Mes o Año). */
public record ResumenProduccionRespuesta(
        String periodo,
        LocalDate desde,
        LocalDate hasta,
        long totalCitasRealizadas,
        long totalServiciosRealizados,
        BigDecimal totalGenerado,
        List<ServicioProduccionRespuesta> servicios) {
}
