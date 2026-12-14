package peluqueria.citas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import peluqueria.clientes.Cliente;
import peluqueria.clientes.RepositorioCliente;
import peluqueria.excepcion.ExcepcionReglaNegocio;
import peluqueria.horario.GestorHorario;
import peluqueria.horario.PropiedadesHorario;
import peluqueria.produccion.GestorProduccion;
import peluqueria.personal.Estilista;
import peluqueria.personal.RepositorioEstilista;
import peluqueria.servicios.RepositorioServicio;
import peluqueria.servicios.Servicio;
import peluqueria.usuarios.Rol;

/** Pruebas de las reglas de negocio de "Modificar la cita". */
class PruebasCitaService {

    private RepositorioCita repositorioCita;
    private RepositorioAgenda repositorioAgenda;
    private RepositorioEstilista repositorioEstilista;
    private CitaService servicio;

    private Servicio servicioCatalogo;
    private Cliente cliente;
    private Estilista estilista;
    private Agenda agenda;
    private Cita cita;
    private LocalDate diaHabil;

    @BeforeEach
    void preparar() {
        repositorioCita = mock(RepositorioCita.class);
        repositorioAgenda = mock(RepositorioAgenda.class);
        repositorioEstilista = mock(RepositorioEstilista.class);
        GestorHorario gestorHorario = mock(GestorHorario.class);
        when(gestorHorario.actual()).thenReturn(new PropiedadesHorario(
                ZoneId.of("America/Caracas"), LocalTime.of(8, 0), LocalTime.of(18, 0), 0));
        servicio = new CitaService(
                repositorioCita,
                repositorioAgenda,
                mock(RepositorioServicio.class),
                repositorioEstilista,
                mock(RepositorioCliente.class),
                mock(GestorProduccion.class),
                gestorHorario);

        servicioCatalogo = new Servicio();
        servicioCatalogo.setId(1L);
        servicioCatalogo.setNombre("Corte");
        servicioCatalogo.setCosto(new BigDecimal("10.00"));
        servicioCatalogo.setDuracionMinutos(30);
        servicioCatalogo.setActivo(true);

        cliente = new Cliente();
        cliente.setId(5L);
        cliente.setNombre("Ana Pérez");

        estilista = new Estilista();
        estilista.setId(2L);
        estilista.setNombre("Luis Gómez");
        estilista.setActivo(true);

        diaHabil = proximoDiaHabil();

        agenda = new Agenda();
        agenda.setId(10L);
        agenda.setEstilista(estilista);
        agenda.setFecha(diaHabil);

        cita = new Cita();
        cita.setId(99L);
        cita.setAgenda(agenda);
        cita.setCliente(cliente);
        cita.setServicio(servicioCatalogo);
        cita.setHoraInicio(LocalTime.of(10, 0));
        cita.setHoraFin(LocalTime.of(10, 30));
        cita.setCosto(new BigDecimal("10.00"));
        cita.setEstado(EstadoCita.CONFIRMADA);
    }

    private static LocalDate proximoDiaHabil() {
        LocalDate fecha = LocalDate.now().plusDays(1);
        while (fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            fecha = fecha.plusDays(1);
        }
        return fecha;
    }

    private void prepararCitaExistente() {
        when(repositorioCita.buscarDetallePorId(99L)).thenReturn(Optional.of(cita));
        when(repositorioEstilista.findById(2L)).thenReturn(Optional.of(estilista));
        when(repositorioEstilista.buscarServicios(2L)).thenReturn(List.of(servicioCatalogo));
        when(repositorioAgenda.findByEstilistaIdAndFecha(2L, diaHabil)).thenReturn(Optional.of(agenda));
        when(repositorioCita.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void modificaLaFechaLaHoraYElEstilistaDeLaCita() {
        prepararCitaExistente();
        when(repositorioCita.buscarPorEstilistaYFecha(2L, diaHabil, EstadoCita.CANCELADA))
                .thenReturn(List.of());
        when(repositorioCita.buscarPorClienteYFecha(5L, diaHabil, EstadoCita.CANCELADA))
                .thenReturn(List.of());

        CitaRespuesta respuesta = servicio.modificar(
                99L, new SolicitudModificarCita(diaHabil, LocalTime.of(11, 0), 2L), 1L, Rol.ADMIN);

        assertEquals(diaHabil, respuesta.fecha());
        assertEquals(LocalTime.of(11, 0), respuesta.horaInicio());
        assertEquals(LocalTime.of(11, 30), respuesta.horaFin());
        assertEquals(2L, respuesta.estilistaId());
    }

    @Test
    void creaLaAgendaDelDiaCuandoTodaviaNoExiste() {
        prepararCitaExistente();
        when(repositorioAgenda.findByEstilistaIdAndFecha(2L, diaHabil)).thenReturn(Optional.empty());
        when(repositorioAgenda.save(any(Agenda.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repositorioCita.buscarPorEstilistaYFecha(2L, diaHabil, EstadoCita.CANCELADA))
                .thenReturn(List.of());
        when(repositorioCita.buscarPorClienteYFecha(5L, diaHabil, EstadoCita.CANCELADA))
                .thenReturn(List.of());

        CitaRespuesta respuesta = servicio.modificar(
                99L, new SolicitudModificarCita(diaHabil, LocalTime.of(11, 0), 2L), 1L, Rol.ADMIN);

        verify(repositorioAgenda).save(any(Agenda.class));
        assertEquals(diaHabil, respuesta.fecha());
    }

    @Test
    void rechazaModificarUnaCitaCancelada() {
        cita.setEstado(EstadoCita.CANCELADA);
        prepararCitaExistente();

        ExcepcionReglaNegocio error = assertThrows(ExcepcionReglaNegocio.class, () -> servicio.modificar(
                99L, new SolicitudModificarCita(diaHabil, LocalTime.of(11, 0), 2L), 1L, Rol.ADMIN));

        assertEquals("NOT_MODIFIABLE", error.getCodigo());
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
    }

    @Test
    void rechazaElHorarioSiElEstilistaYaTieneOtraCita() {
        prepararCitaExistente();

        Cita ocupada = new Cita();
        ocupada.setId(100L);
        ocupada.setAgenda(agenda);
        ocupada.setHoraInicio(LocalTime.of(11, 0));
        ocupada.setHoraFin(LocalTime.of(11, 30));
        when(repositorioCita.buscarPorEstilistaYFecha(2L, diaHabil, EstadoCita.CANCELADA))
                .thenReturn(List.of(ocupada));

        ExcepcionReglaNegocio error = assertThrows(ExcepcionReglaNegocio.class, () -> servicio.modificar(
                99L, new SolicitudModificarCita(diaHabil, LocalTime.of(11, 0), 2L), 1L, Rol.ADMIN));

        assertEquals("STYLIST_BUSY", error.getCodigo());
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
    }

    @Test
    void rechazaElHorarioSiElClienteYaTieneOtraCita() {
        prepararCitaExistente();
        when(repositorioCita.buscarPorEstilistaYFecha(2L, diaHabil, EstadoCita.CANCELADA))
                .thenReturn(List.of());

        Cita ocupada = new Cita();
        ocupada.setId(101L);
        ocupada.setAgenda(agenda);
        ocupada.setHoraInicio(LocalTime.of(11, 0));
        ocupada.setHoraFin(LocalTime.of(11, 30));
        when(repositorioCita.buscarPorClienteYFecha(5L, diaHabil, EstadoCita.CANCELADA))
                .thenReturn(List.of(ocupada));

        ExcepcionReglaNegocio error = assertThrows(ExcepcionReglaNegocio.class, () -> servicio.modificar(
                99L, new SolicitudModificarCita(diaHabil, LocalTime.of(11, 0), 2L), 1L, Rol.ADMIN));

        assertEquals("CLIENT_BUSY", error.getCodigo());
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
    }

    @Test
    void rechazaSiElEstilistaNoOfreceElServicioDeLaCita() {
        prepararCitaExistente();
        when(repositorioEstilista.buscarServicios(2L)).thenReturn(List.of());

        ExcepcionReglaNegocio error = assertThrows(ExcepcionReglaNegocio.class, () -> servicio.modificar(
                99L, new SolicitudModificarCita(diaHabil, LocalTime.of(11, 0), 2L), 1L, Rol.ADMIN));

        assertEquals("SERVICE_NOT_OFFERED", error.getCodigo());
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
    }

    @Test
    void rechazaSiElEstilistaEstaInactivo() {
        prepararCitaExistente();
        estilista.setActivo(false);

        ExcepcionReglaNegocio error = assertThrows(ExcepcionReglaNegocio.class, () -> servicio.modificar(
                99L, new SolicitudModificarCita(diaHabil, LocalTime.of(11, 0), 2L), 1L, Rol.ADMIN));

        assertEquals("INACTIVE_STYLIST", error.getCodigo());
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
    }

    @Test
    void rechazaSiElPersonalIntentaMoverUnaCitaAjena() {
        prepararCitaExistente();

        ExcepcionReglaNegocio error = assertThrows(ExcepcionReglaNegocio.class, () -> servicio.modificar(
                99L, new SolicitudModificarCita(diaHabil, LocalTime.of(11, 0), 2L), 7L, Rol.PERSONAL));

        assertEquals("FORBIDDEN", error.getCodigo());
        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }
}
