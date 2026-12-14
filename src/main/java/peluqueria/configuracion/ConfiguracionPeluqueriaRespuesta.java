package peluqueria.configuracion;

import java.time.LocalTime;

/**
 * Datos publicos de la peluqueria que usan las vistas: nombre, telefono corporativo,
 * horario legible, moneda y el horario en formato de hora para la agenda.
 */
public record ConfiguracionPeluqueriaRespuesta(
        String nombrePeluqueria,
        String telefono,
        String horarioAtencion,
        String moneda,
        LocalTime horaApertura,
        LocalTime horaCierre) {
}
