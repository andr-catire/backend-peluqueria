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

import peluqueria.citas.Cita;

/**
 * Lógica de negocio del módulo de producción diaria y reportes por periodo.
 */
@Service
public class GestorProduccion {

    private static final ZoneId ZONA_HORARIA = ZoneId.of("America/Caracas");

    private final RepositorioProduccion repositorioProduccion;

    public GestorProduccion(RepositorioProduccion repositorioProduccion) {
        this.repositorioProduccion = repositorioProduccion;
    }

    /**
     * Registra en producción el servicio ejecutado de una cita verificada como realizada.
     * Es idempotente: si ya existe un registro para la cita, no duplica.
     */
    @Transactional
    public void registrarDesdeCita(Cita cita) {
        if (cita.getId() != null && repositorioProduccion.existsByCitaId(cita.getId())) {
            return;
        }

        Produccion registro = new Produccion();
        registro.setCitaId(cita.getId());
        registro.setServicioId(cita.getServicio().getId());
        registro.setServicioNombre(cita.getServicio().getNombre());
        registro.setPrecioFinal(cita.getCosto());
        registro.setFechaRealizacion(
                LocalDateTime.of(cita.getAgenda().getFecha(), cita.getHoraInicio()));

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

        List<Object[]> filasTotales = repositorioProduccion.resumirTotales(desdeDt, hastaDt);
        long totalCitas = 0L;
        long totalServicios = 0L;
        BigDecimal totalGenerado = BigDecimal.ZERO;

        if (!filasTotales.isEmpty()) {
            Object[] fila = filasTotales.getFirst();
            totalCitas = ((Number) fila[0]).longValue();
            totalServicios = ((Number) fila[1]).longValue();
            totalGenerado = (BigDecimal) fila[2];
        }

        List<Object[]> filasServicios = repositorioProduccion.resumirPorServicio(desdeDt, hastaDt);
        List<ServicioProduccionRespuesta> servicios = new ArrayList<>();

        for (Object[] fila : filasServicios) {
            Long servicioId = fila[0] != null ? ((Number) fila[0]).longValue() : null;
            String nombre = (String) fila[1];
            long cantidad = ((Number) fila[2]).longValue();
            long citasServicio = ((Number) fila[3]).longValue();
            BigDecimal monto = (BigDecimal) fila[4];

            double porcentaje = 0.0;
            if (totalGenerado.compareTo(BigDecimal.ZERO) > 0) {
                porcentaje = monto.multiply(BigDecimal.valueOf(100))
                        .divide(totalGenerado, 1, RoundingMode.HALF_UP)
                        .doubleValue();
            }

            servicios.add(new ServicioProduccionRespuesta(
                    servicioId, nombre, cantidad, citasServicio, monto, porcentaje));
        }

        return new ResumenProduccionRespuesta(
                periodo.name(),
                inicio,
                finExclusivo.minusDays(1),
                totalCitas,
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
