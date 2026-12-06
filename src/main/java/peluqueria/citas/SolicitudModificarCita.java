package peluqueria.citas;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;

/**
 * Datos para reprogramar una cita: nueva fecha, nueva hora de inicio y estilista que la atenderá.
 * El servicio y el cliente no cambian, por eso no vienen en la solicitud.
 */
public record SolicitudModificarCita(
        @NotNull(message = "La fecha es obligatoria")
        @FutureOrPresent(message = "No se puede mover una cita a una fecha pasada")
        LocalDate fecha,

        @NotNull(message = "La hora de inicio es obligatoria")
        LocalTime horaInicio,

        @NotNull(message = "El estilista es obligatorio")
        Long estilistaId
) {}
