package peluqueria.citas;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import peluqueria.excepcion.ExcepcionRecursoNoEncontrado;
import peluqueria.excepcion.ExcepcionReglaNegocio;
import peluqueria.horario.GestorHorario;
import peluqueria.horario.PropiedadesHorario;
import peluqueria.clientes.Cliente;
import peluqueria.personal.Estilista;
import peluqueria.produccion.GestorProduccion;
import peluqueria.servicios.Servicio;
import peluqueria.usuarios.Rol;
import peluqueria.clientes.RepositorioCliente;
import peluqueria.personal.RepositorioEstilista;
import peluqueria.servicios.RepositorioServicio;
import peluqueria.personal.EstilistaResumenRespuesta;
@Service
public class CitaService {

    private static final ZoneId ZONA_HORARIA = ZoneId.of("America/Caracas");
    private static final int INTERVALO_MINUTOS = 30;

    private final RepositorioCita repositorioCita;
    private final RepositorioAgenda repositorioAgenda;
    private final RepositorioServicio repositorioServicio;
    private final RepositorioEstilista repositorioEstilista;
    private final RepositorioCliente repositorioCliente;
    private final GestorProduccion gestorProduccion;
    private final GestorHorario gestorHorario;

    public CitaService(
            RepositorioCita repositorioCita,
            RepositorioAgenda repositorioAgenda,
            RepositorioServicio repositorioServicio,
            RepositorioEstilista repositorioEstilista,
            RepositorioCliente repositorioCliente,
            GestorProduccion gestorProduccion,
            GestorHorario gestorHorario) {
        this.repositorioCita = repositorioCita;
        this.repositorioAgenda = repositorioAgenda;
        this.repositorioServicio = repositorioServicio;
        this.repositorioEstilista = repositorioEstilista;
        this.repositorioCliente = repositorioCliente;
        this.gestorProduccion = gestorProduccion;
        this.gestorHorario = gestorHorario;
    }

    /** Lista los estilistas activos que ofrecen un servicio activo específico. */
    @Transactional(readOnly = true)
    public List<EstilistaResumenRespuesta> obtenerEstilistasPorServicio(Long servicioId) {
        repositorioServicio.findById(servicioId)
                .filter(Servicio::isActivo)
                .orElseThrow(() -> ExcepcionReglaNegocio.noEncontrado(
                        "NOT_FOUND", "El servicio no existe."));

        return repositorioEstilista.buscarPorServicio(servicioId).stream()
                .map(estilista -> new EstilistaResumenRespuesta(
                        estilista.getId(), estilista.getNombre(), estilista.getEmail()))
                .toList();
    }

    /** Calcula las horas disponibles (en formato HH:mm) para un estilista y fecha dados. */
    @Transactional(readOnly = true)
    public List<String> obtenerDisponibilidad(Long servicioId, Long estilistaId, LocalDate fecha, Long clienteId) {
        Servicio servicio = repositorioServicio.findById(servicioId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("El servicio no existe."));

        if (!servicio.isActivo()) {
            return List.of();
        }

        // Si es domingo, cerrado
        if (fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return List.of();
        }

        // No más de 7 días adelante ni fechas pasadas
        LocalDate hoy = LocalDate.now();
        if (fecha.isBefore(hoy) || fecha.isAfter(hoy.plusDays(7))) {
            return List.of();
        }

        int duracion = servicio.getDuracionMinutos();
        List<Cita> citasEstilista = repositorioCita.buscarPorEstilistaYFecha(estilistaId, fecha, EstadoCita.CANCELADA);
        List<Cita> citasCliente = clienteId != null
                ? repositorioCita.buscarPorClienteYFecha(clienteId, fecha, EstadoCita.CANCELADA)
                : List.of();

        List<String> disponibles = new ArrayList<>();
        PropiedadesHorario horario = gestorHorario.actual();
        LocalTime actual = horario.apertura();
        LocalTime ahoraHora = LocalTime.now();

        while (!actual.plusMinutes(duracion).isAfter(horario.cierre())) {
            LocalTime fin = actual.plusMinutes(duracion);

            // Si es hoy, no permitir horas que ya pasaron
            if (fecha.equals(hoy) && !actual.isAfter(ahoraHora.plusMinutes(10))) {
                actual = actual.plusMinutes(INTERVALO_MINUTOS);
                continue;
            }

            boolean conflictoEstilista = seSolapa(actual, fin, citasEstilista);
            boolean conflictoCliente = seSolapa(actual, fin, citasCliente);

            if (!conflictoEstilista && !conflictoCliente) {
                disponibles.add(actual.toString());
            }

            actual = actual.plusMinutes(INTERVALO_MINUTOS);
        }

        return disponibles;
    }

    /** Agenda una nueva cita. */
    @Transactional
    public CitaRespuesta agendar(SolicitudAgendarCita solicitud, Long clienteId) {
        LocalDate fecha = solicitud.fecha();
        LocalTime inicio = solicitud.horaInicio();

        LocalDate hoy = LocalDate.now();
        if (fecha.isBefore(hoy)) {
            throw ExcepcionReglaNegocio.invalida("PAST_DATE", "No puedes agendar en fechas pasadas.");
        }
        if (fecha.equals(hoy) && !inicio.isAfter(LocalTime.now().plusMinutes(5))) {
            throw ExcepcionReglaNegocio.invalida("PAST_TIME", "El horario seleccionado ya ha pasado para el día de hoy.");
        }
        if (fecha.isAfter(hoy.plusDays(7))) {
            throw ExcepcionReglaNegocio.invalida("DATE_OUT_OF_RANGE", "Solo se puede agendar citas con un máximo de 7 días de anticipación.");
        }
        if (fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            throw ExcepcionReglaNegocio.invalida("CLOSED_DAY", "La peluquería permanece cerrada los domingos.");
        }

        Servicio servicio = repositorioServicio.findById(solicitud.servicioId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("El servicio no existe."));
        if (!servicio.isActivo()) {
            throw ExcepcionReglaNegocio.invalida("INACTIVE_SERVICE", "El servicio no se encuentra activo.");
        }

        Cliente cliente = repositorioCliente.findById(clienteId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("No se encontró el perfil de cliente."));

        LocalTime fin = inicio.plusMinutes(servicio.getDuracionMinutos());
        PropiedadesHorario horario = gestorHorario.actual();
        if (inicio.isBefore(horario.apertura()) || fin.isAfter(horario.cierre())) {
            throw ExcepcionReglaNegocio.invalida("OUT_OF_HOURS",
                    "El servicio excede el horario de atención (" + horario.apertura()
                            + " a " + horario.cierre() + ").");
        }

        // Validar que el estilista existe, está activo y ofrece el servicio
        Estilista estilista = obtenerEstilistaActivo(solicitud.estilistaId());
        List<Servicio> serviciosEstilista = repositorioEstilista.buscarServicios(solicitud.estilistaId());
        boolean ofrece = serviciosEstilista.stream().anyMatch(s -> s.getId().equals(servicio.getId()));
        if (!ofrece) {
            throw ExcepcionReglaNegocio.invalida("SERVICE_NOT_OFFERED", "El estilista seleccionado no ofrece este servicio.");
        }

        // Validar conflicto de horario del estilista
        List<Cita> citasEstilista = repositorioCita.buscarPorEstilistaYFecha(solicitud.estilistaId(), fecha, EstadoCita.CANCELADA);
        if (seSolapa(inicio, fin, citasEstilista)) {
            throw ExcepcionReglaNegocio.conflicto("STYLIST_BUSY", "El estilista ya tiene una cita reservada en ese horario.");
        }

        // Validar conflicto de horario del cliente
        List<Cita> citasCliente = repositorioCita.buscarPorClienteYFecha(clienteId, fecha, EstadoCita.CANCELADA);
        if (seSolapa(inicio, fin, citasCliente)) {
            throw ExcepcionReglaNegocio.conflicto("CLIENT_BUSY", "Ya tienes una cita agendada en ese mismo horario.");
        }

        // Obtener o crear la agenda del día para el estilista
        Agenda agenda = obtenerOCrearAgenda(estilista, fecha);

        Cita cita = new Cita();
        cita.setAgenda(agenda);
        cita.setCliente(cliente);
        cita.setServicio(servicio);
        cita.setHoraInicio(inicio);
        cita.setHoraFin(fin);
        cita.setCosto(servicio.getCosto());
        cita.setEstado(EstadoCita.CONFIRMADA);

        Cita guardada = repositorioCita.save(cita);
        return CitaRespuesta.desde(guardada);
    }

    /** Reprograma una cita existente: cambia la fecha, la hora y el estilista que la atiende. */
    @Transactional
    public CitaRespuesta modificar(Long citaId, SolicitudModificarCita solicitud, Long usuarioId, Rol rol) {
        Cita cita = repositorioCita.buscarDetallePorId(citaId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("La cita no existe."));

        if (cita.getEstado() != EstadoCita.PENDIENTE && cita.getEstado() != EstadoCita.CONFIRMADA) {
            throw ExcepcionReglaNegocio.invalida("NOT_MODIFIABLE",
                    "Solo se pueden reprogramar citas pendientes o confirmadas.");
        }

        Long estilistaActualId = cita.getAgenda().getEstilista().getId();
        if (rol == Rol.PERSONAL) {
            if (!estilistaActualId.equals(usuarioId)) {
                throw new ExcepcionReglaNegocio("FORBIDDEN",
                        "Solo puedes modificar las citas de tu propia agenda.", HttpStatus.FORBIDDEN);
            }
            if (!solicitud.estilistaId().equals(usuarioId)) {
                throw new ExcepcionReglaNegocio("FORBIDDEN",
                        "Solo puedes reasignar la cita a tu propia agenda.", HttpStatus.FORBIDDEN);
            }
        }
        // El cliente solo reprograma sus propias citas; nunca las de otra persona.
        if (rol == Rol.CLIENTE && !cita.getCliente().getId().equals(usuarioId)) {
            throw new ExcepcionReglaNegocio("FORBIDDEN",
                    "Solo puedes modificar tus propias citas.", HttpStatus.FORBIDDEN);
        }

        LocalDate fecha = solicitud.fecha();
        LocalTime inicio = solicitud.horaInicio();
        LocalDate hoy = LocalDate.now();

        if (fecha.isBefore(hoy)) {
            throw ExcepcionReglaNegocio.invalida("PAST_DATE", "No puedes mover una cita a fechas pasadas.");
        }
        if (fecha.equals(hoy) && !inicio.isAfter(LocalTime.now().plusMinutes(5))) {
            throw ExcepcionReglaNegocio.invalida("PAST_TIME",
                    "La hora seleccionada ya ha pasado para el día de hoy.");
        }
        if (fecha.isAfter(hoy.plusDays(7))) {
            throw ExcepcionReglaNegocio.invalida("DATE_OUT_OF_RANGE",
                    "Solo se puede reprogramar con un máximo de 7 días de anticipación.");
        }
        if (fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            throw ExcepcionReglaNegocio.invalida("CLOSED_DAY", "La peluquería permanece cerrada los domingos.");
        }

        Servicio servicio = cita.getServicio();
        if (!servicio.isActivo()) {
            throw ExcepcionReglaNegocio.invalida("INACTIVE_SERVICE",
                    "El servicio de esta cita no se encuentra activo.");
        }

        LocalTime fin = inicio.plusMinutes(servicio.getDuracionMinutos());
        PropiedadesHorario horario = gestorHorario.actual();
        if (inicio.isBefore(horario.apertura()) || fin.isAfter(horario.cierre())) {
            throw ExcepcionReglaNegocio.invalida("OUT_OF_HOURS",
                    "El servicio excede el horario de atención (" + horario.apertura()
                            + " a " + horario.cierre() + ").");
        }

        // El estilista nuevo también tiene que existir, estar activo y ofrecer el servicio de la cita.
        Estilista estilista = obtenerEstilistaActivo(solicitud.estilistaId());
        List<Servicio> serviciosEstilista = repositorioEstilista.buscarServicios(solicitud.estilistaId());
        boolean ofrece = serviciosEstilista.stream().anyMatch(s -> s.getId().equals(servicio.getId()));
        if (!ofrece) {
            throw ExcepcionReglaNegocio.invalida("SERVICE_NOT_OFFERED",
                    "El estilista seleccionado no ofrece este servicio.");
        }

        // Se excluye la propia cita: no puede chocar consigo misma.
        List<Cita> citasEstilista = repositorioCita.buscarPorEstilistaYFecha(
                solicitud.estilistaId(), fecha, EstadoCita.CANCELADA);
        if (seSolapa(inicio, fin, citasEstilista, citaId)) {
            throw ExcepcionReglaNegocio.conflicto("STYLIST_BUSY",
                    "El estilista ya tiene una cita reservada en ese horario.");
        }

        Long clienteId = cita.getCliente().getId();
        List<Cita> citasCliente = repositorioCita.buscarPorClienteYFecha(clienteId, fecha, EstadoCita.CANCELADA);
        if (seSolapa(inicio, fin, citasCliente, citaId)) {
            throw ExcepcionReglaNegocio.conflicto("CLIENT_BUSY",
                    "El cliente ya tiene otra cita agendada en ese mismo horario.");
        }

        cita.setAgenda(obtenerOCrearAgenda(estilista, fecha));
        cita.setHoraInicio(inicio);
        cita.setHoraFin(fin);

        return CitaRespuesta.desde(repositorioCita.save(cita));
    }

    /**
     * Cancela una cita programada (pendiente o confirmada). No se borra: cambia de estado,
     * para que quede en el historial y libere el horario del estilista.
     * El PERSONAL solo puede cancelar las citas de su propia agenda.
     */
    @Transactional
    public CitaRespuesta cancelar(Long citaId, Long usuarioId, Rol rol) {
        Cita cita = repositorioCita.buscarDetallePorId(citaId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("La cita no existe."));

        if (cita.getEstado() == EstadoCita.CANCELADA) {
            throw ExcepcionReglaNegocio.conflicto("ALREADY_CANCELLED",
                    "La cita ya está cancelada.");
        }

        if (cita.getEstado() != EstadoCita.PENDIENTE && cita.getEstado() != EstadoCita.CONFIRMADA) {
            throw ExcepcionReglaNegocio.invalida("NOT_CANCELLABLE",
                    "Solo se pueden cancelar citas pendientes o confirmadas.");
        }

        LocalDateTime finCita = LocalDateTime.of(cita.getAgenda().getFecha(), cita.getHoraFin());
        if (finCita.isBefore(LocalDateTime.now(ZONA_HORARIA))) {
            throw ExcepcionReglaNegocio.invalida(
                    "APPOINTMENT_FINISHED",
                    "La cita ya terminó: verifícala como realizada o no asistió.");
        }

        Long estilistaId = cita.getAgenda().getEstilista().getId();
        if (rol == Rol.PERSONAL && !estilistaId.equals(usuarioId)) {
            throw new ExcepcionReglaNegocio("FORBIDDEN",
                    "Solo puedes cancelar las citas de tu propia agenda.", HttpStatus.FORBIDDEN);
        }

        cita.setEstado(EstadoCita.CANCELADA);
        return CitaRespuesta.desde(repositorioCita.save(cita));
    }

    /** Devuelve el estilista si existe y está activo; si no, corta la operación. */
    private Estilista obtenerEstilistaActivo(Long estilistaId) {
        Estilista estilista = repositorioEstilista.findById(estilistaId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("No se encontró el estilista."));
        if (!estilista.isActivo()) {
            throw ExcepcionReglaNegocio.invalida("INACTIVE_STYLIST",
                    "El estilista seleccionado no está disponible.");
        }
        return estilista;
    }

    /** Devuelve la agenda del estilista para esa fecha; la crea si todavía no existe. */
    private Agenda obtenerOCrearAgenda(Estilista estilista, LocalDate fecha) {
        return repositorioAgenda.findByEstilistaIdAndFecha(estilista.getId(), fecha)
                .orElseGet(() -> {
                    Agenda nueva = new Agenda();
                    nueva.setEstilista(estilista);
                    nueva.setFecha(fecha);
                    return repositorioAgenda.save(nueva);
                });
    }

    /** Lista las citas de un cliente. */
    @Transactional(readOnly = true)
    public List<CitaRespuesta> obtenerMisCitas(Long clienteId) {
        return repositorioCita.buscarPorCliente(clienteId)
                .stream()
                .map(CitaRespuesta::desde)
                .toList();
    }

    /** Lista las citas de un día para la agenda (Admin / Estilista). */
    @Transactional(readOnly = true)
    public List<CitaRespuesta> obtenerCitasDelDia(LocalDate fecha, Long estilistaId) {
        List<Cita> citas = (estilistaId != null)
                ? repositorioCita.buscarDelDiaPorEstilista(estilistaId, fecha, EstadoCita.CANCELADA)
                : repositorioCita.buscarDelDia(fecha, EstadoCita.CANCELADA);

        return citas.stream().map(CitaRespuesta::desde).toList();
    }

    /** Lista las citas para la agenda semanal (Admin / Estilista). */
    @Transactional(readOnly = true)
    public List<CitaRespuesta> obtenerAgendaSemanal(LocalDate fechaInicio, LocalDate fechaFin, Long estilistaId) {
        List<Cita> citas = (estilistaId != null)
                ? repositorioCita.buscarSemanalPorEstilista(estilistaId, fechaInicio, fechaFin, EstadoCita.CANCELADA)
                : repositorioCita.buscarSemanal(fechaInicio, fechaFin, EstadoCita.CANCELADA);

        return citas.stream().map(CitaRespuesta::desde).toList();
    }

    /** Lista las citas cuya hora de fin ya pasó y esperan verificación del administrador. */
    @Transactional(readOnly = true)
    public List<CitaRespuesta> obtenerPendientesDeVerificacion() {
        LocalDate hoy = LocalDate.now(ZONA_HORARIA);
        LocalTime ahora = LocalTime.now(ZONA_HORARIA);
        return repositorioCita.buscarPendientesDeVerificacion(
                        hoy, ahora, List.of(EstadoCita.PENDIENTE, EstadoCita.CONFIRMADA))
                .stream()
                .map(CitaRespuesta::desde)
                .toList();
    }

    /**
     * Marca una cita vencida como REALIZADA (COMPLETADA + registro en producción),
     * NO_ASISTIO o CANCELADA.
     */
    @Transactional
    public CitaRespuesta verificarCita(Long citaId, AccionVerificacionCita accion) {
        Cita cita = repositorioCita.buscarDetallePorId(citaId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("La cita no existe."));

        if (cita.getEstado() != EstadoCita.PENDIENTE && cita.getEstado() != EstadoCita.CONFIRMADA) {
            throw ExcepcionReglaNegocio.invalida("ALREADY_VERIFIED",
                    "La cita ya fue verificada o cancelada.");
        }

        LocalDateTime finCita = LocalDateTime.of(cita.getAgenda().getFecha(), cita.getHoraFin());
        if (finCita.isAfter(LocalDateTime.now(ZONA_HORARIA))) {
            throw ExcepcionReglaNegocio.invalida("APPOINTMENT_NOT_FINISHED",
                    "Solo puedes verificar citas cuyo horario de fin ya haya pasado.");
        }

        switch (accion) {
            case REALIZADA -> cita.setEstado(EstadoCita.COMPLETADA);
            case NO_ASISTIO -> cita.setEstado(EstadoCita.NO_ASISTIO);
            case CANCELADA -> cita.setEstado(EstadoCita.CANCELADA);
        }

        Cita guardada = repositorioCita.save(cita);

        if (accion == AccionVerificacionCita.REALIZADA) {
            gestorProduccion.registrarDesdeCita(
                    guardada.getId(),
                    guardada.getServicio().getId(),
                    guardada.getServicio().getNombre(),
                    guardada.getCosto(),
                    LocalDateTime.of(guardada.getAgenda().getFecha(), guardada.getHoraInicio()));
        }

        return CitaRespuesta.desde(guardada);
    }

    private static boolean seSolapa(LocalTime inicio, LocalTime fin, List<Cita> citas) {
        return seSolapa(inicio, fin, citas, null);
    }

    private static boolean seSolapa(LocalTime inicio, LocalTime fin, List<Cita> citas, Long citaExcluidaId) {
        for (Cita c : citas) {
            if (citaExcluidaId != null && citaExcluidaId.equals(c.getId())) {
                continue;
            }
            // Se solapa si inicio < c.fin Y fin > c.inicio
            if (inicio.isBefore(c.getHoraFin()) && fin.isAfter(c.getHoraInicio())) {
                return true;
            }
        }
        return false;
    }
}
