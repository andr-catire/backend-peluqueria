package peluqueria.citas;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import peluqueria.usuarios.Rol;
import peluqueria.usuarios.Usuario;
import peluqueria.seguridad.UsuarioActual;
import peluqueria.personal.EstilistaResumenRespuesta;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class ControladorCita {

    private final CitaService citaService;
    private final UsuarioActual usuarioActual;

    public ControladorCita(CitaService citaService, UsuarioActual usuarioActual) {
        this.citaService = citaService;
        this.usuarioActual = usuarioActual;
    }

    /** Lista los estilistas que ofrecen un servicio dado. */
    @GetMapping("/servicios/{servicioId}/estilistas")
    public List<EstilistaResumenRespuesta> obtenerEstilistas(@PathVariable Long servicioId) {
        return citaService.obtenerEstilistasPorServicio(servicioId);
    }

    /** Consulta las horas disponibles de un estilista en una fecha para un servicio. */
    @GetMapping("/citas/disponibilidad")
    public List<String> obtenerDisponibilidad(
            @RequestParam Long servicioId,
            @RequestParam Long estilistaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        Long clienteId = null;
        try {
            clienteId = usuarioActual.id();
        } catch (Exception ignored) {
            // Usuario no autenticado todavía consultando horas
        }
        return citaService.obtenerDisponibilidad(servicioId, estilistaId, fecha, clienteId);
    }

    /** Agenda una nueva cita (cliente autenticado o admin). */
    @PostMapping("/citas")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    public ResponseEntity<CitaRespuesta> agendar(@Valid @RequestBody SolicitudAgendarCita solicitud) {
        Long clienteId = usuarioActual.id();
        CitaRespuesta respuesta = citaService.agendar(solicitud, clienteId);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    /** Obtiene el historial de citas del cliente autenticado. */
    @GetMapping("/citas/mis-citas")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    public List<CitaRespuesta> obtenerMisCitas() {
        return citaService.obtenerMisCitas(usuarioActual.id());
    }

    /** Obtiene las citas de un día para administradores o estilistas. */
    @GetMapping("/citas/del-dia")
    @PreAuthorize("hasAnyRole('ADMIN', 'PERSONAL')")
    public List<CitaRespuesta> obtenerCitasDelDia(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) Long estilistaId) {
        var usuario = usuarioActual.usuario();
        if (usuario.getRol() == Rol.PERSONAL) {
            estilistaId = usuario.getId();
        }
        return citaService.obtenerCitasDelDia(fecha, estilistaId);
    }

    /** Obtiene la agenda semanal para administradores o estilistas. */
    @GetMapping("/citas/agenda-semanal")
    @PreAuthorize("hasAnyRole('ADMIN', 'PERSONAL')")
    public List<CitaRespuesta> obtenerAgendaSemanal(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(required = false) Long estilistaId) {
        var usuario = usuarioActual.usuario();
        if (usuario.getRol() == Rol.PERSONAL) {
            estilistaId = usuario.getId();
        }
        return citaService.obtenerAgendaSemanal(fechaInicio, fechaFin, estilistaId);
    }

    /** Reprograma una cita: el ADMIN y el PERSONAL mueven cualquiera; el CLIENTE, las suyas. */
    @PutMapping("/citas/{id}")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN', 'PERSONAL')")
    public CitaRespuesta modificar(@PathVariable Long id, @Valid @RequestBody SolicitudModificarCita solicitud) {
        Usuario usuario = usuarioActual.usuario();
        return citaService.modificar(id, solicitud, usuario.getId(), usuario.getRol());
    }

    /** Lista las citas cuyo horario de fin ya pasó y esperan verificación. Solo ADMIN. */
    @GetMapping("/citas/pendientes-verificacion")
    @PreAuthorize("hasRole('ADMIN')")
    public List<CitaRespuesta> obtenerPendientesDeVerificacion() {
        return citaService.obtenerPendientesDeVerificacion();
    }

    /** Verifica si una cita vencida fue realizada, no asistió o cancelada. Solo ADMIN. */
    @PostMapping("/citas/{id}/verificar")
    @PreAuthorize("hasRole('ADMIN')")
    public CitaRespuesta verificar(
            @PathVariable Long id,
            @Valid @RequestBody SolicitudVerificarCita solicitud) {
        return citaService.verificarCita(id, solicitud.accion());
    }

    /** Cancela una cita programada. Solo ADMIN y PERSONAL; el PERSONAL, solo su propia agenda. */
    @PostMapping("/citas/{id}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN', 'PERSONAL')")
    public CitaRespuesta cancelar(@PathVariable Long id) {
        Usuario usuario = usuarioActual.usuario();
        return citaService.cancelar(id, usuario.getId(), usuario.getRol());
    }
}
