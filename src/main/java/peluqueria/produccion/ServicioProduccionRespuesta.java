package peluqueria.produccion;

import java.math.BigDecimal;

/** Métricas acumuladas de un servicio en el periodo consultado. */
public record ServicioProduccionRespuesta(
        Long servicioId,
        String nombreServicio,
        long cantidadRealizada,
        long citasRealizadas,
        BigDecimal totalGenerado,
        double porcentajeParticipacion) {
}
