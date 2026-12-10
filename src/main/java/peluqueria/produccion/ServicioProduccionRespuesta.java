package peluqueria.produccion;

import java.math.BigDecimal;

/** Métricas acumuladas de un servicio en el periodo consultado. */
public record ServicioProduccionRespuesta(
        Long servicioId,
        String nombreServicio,
        long cantidadRealizada,
        BigDecimal totalGenerado,
        double porcentajeParticipacion) {
}
