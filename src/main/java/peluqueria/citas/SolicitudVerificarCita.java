package peluqueria.citas;

import jakarta.validation.constraints.NotNull;

/** Solicitud para verificar si una cita vencida se realizó o no. */
public record SolicitudVerificarCita(@NotNull AccionVerificacionCita accion) {
}
