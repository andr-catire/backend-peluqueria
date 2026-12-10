package peluqueria.produccion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lógica de negocio del módulo de producción diaria y reportes por periodo.
 *
 * <p>No depende del módulo citas: recibe los datos de la cita ya verificada como valores simples
 * (identificador, servicio, precio y fecha), así la dependencia va en una sola dirección
 * (citas → produccion).
 */
@Service
public class GestorProduccion {

    private static final ZoneId ZONA_HORARIA = ZoneId.of("America/Caracas");

    private final RepositorioProduccion repositorioProduccion;

    public GestorProduccion(RepositorioProduccion repositorioProduccion) {
        this.repositorioProduccion = repositorioProduccion;
    }

    /**
     * Registra en producción un servicio realizado, congelando servicio, precio y fecha de la cita.
     * Es idempotente: si ya existe un registro para esa cita, no duplica.
     */
    @Transactional
    public void registrarDesdeCita(
            Long citaId,
            Long servicioId,
            String servicioNombre,
            BigDecimal precioFinal,
            LocalDateTime fechaRealizacion) {

        if (citaId != null && repositorioProduccion.existsByCitaId(citaId)) {
            return;
        }

        Produccion registro = new Produccion();
        registro.setCitaId(citaId);
        registro.setServicioId(servicioId);
        registro.setServicioNombre(servicioNombre);
        registro.setPrecioFinal(precioFinal);
        registro.setFechaRealizacion(fechaRealizacion);

        repositorioProduccion.save(registro);
    }

    /** Calcula el resumen de producción para el periodo indicado usando la fecha actual del salón. */
    @Transactional(readOnly = true)
    public ResumenProduccionRespuesta obtenerResumen(PeriodoReporte periodo) {
        return obtenerResumen(periodo, LocalDate.now(ZONA_HORARIA));
    }

    /** Calcula el resumen de producción para el periodo y la fecha de referencia indicados. */
    @Transactional(readOnly = true)
    public ResumenProduccionRespuesta obtenerResumen(PeriodoReporte periodo, LocalDate referencia) {
        LocalDate fechaBase = referencia != null ? referencia : LocalDate.now(ZONA_HORARIA);
        LocalDate inicio = calcularInicio(periodo, fechaBase);
        LocalDate finExclusivo = calcularFinExclusivo(periodo, inicio);

        LocalDateTime desdeDt = inicio.atStartOfDay();
        LocalDateTime hastaDt = finExclusivo.atStartOfDay();

        long totalServicios = 0L;
        BigDecimal totalGenerado = BigDecimal.ZERO;

        List<Object[]> filasTotales = repositorioProduccion.resumirTotales(desdeDt, hastaDt);
        if (!filasTotales.isEmpty()) {
            Object[] fila = filasTotales.getFirst();
            totalServicios = ((Number) fila[0]).longValue();
            totalGenerado = (BigDecimal) fila[1];
        }

        List<Object[]> filasServicios = repositorioProduccion.resumirPorServicio(desdeDt, hastaDt);
        List<ServicioProduccionRespuesta> servicios = new ArrayList<>();

        for (Object[] fila : filasServicios) {
            Long servicioId = fila[0] != null ? ((Number) fila[0]).longValue() : null;
            String nombre = (String) fila[1];
            long cantidad = ((Number) fila[2]).longValue();
            BigDecimal monto = (BigDecimal) fila[3];

            double porcentaje = 0.0;
            if (totalGenerado.compareTo(BigDecimal.ZERO) > 0) {
                porcentaje = monto.multiply(BigDecimal.valueOf(100))
                        .divide(totalGenerado, 1, RoundingMode.HALF_UP)
                        .doubleValue();
            }

            servicios.add(new ServicioProduccionRespuesta(
                    servicioId, nombre, cantidad, monto, porcentaje));
        }

        return new ResumenProduccionRespuesta(
                periodo.name(),
                inicio,
                finExclusivo.minusDays(1),
                totalServicios,
                totalGenerado,
                servicios);
    }

    private static LocalDate calcularInicio(PeriodoReporte periodo, LocalDate referencia) {
        return switch (periodo) {
            case HOY -> referencia;
            case SEMANA -> referencia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MES -> referencia.withDayOfMonth(1);
            case ANIO -> referencia.withDayOfYear(1);
        };
    }

    private static LocalDate calcularFinExclusivo(PeriodoReporte periodo, LocalDate inicio) {
        return switch (periodo) {
            case HOY -> inicio.plusDays(1);
            case SEMANA -> inicio.plusWeeks(1);
            case MES -> inicio.plusMonths(1);
            case ANIO -> inicio.plusYears(1);
        };
    }
}
