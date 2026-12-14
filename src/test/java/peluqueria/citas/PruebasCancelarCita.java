package peluqueria.citas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import peluqueria.clientes.Cliente;
import peluqueria.clientes.RepositorioCliente;
import peluqueria.excepcion.ExcepcionRecursoNoEncontrado;
import peluqueria.excepcion.ExcepcionReglaNegocio;
import peluqueria.horario.GestorHorario;
import peluqueria.personal.Estilista;
import peluqueria.personal.RepositorioEstilista;
import peluqueria.produccion.GestorProduccion;
import peluqueria.servicios.RepositorioServicio;
import peluqueria.servicios.Servicio;
import peluqueria.usuarios.Rol;

/** Pruebas unitarias de la cancelación de citas programadas. */
class PruebasCancelarCita {

    private static final Long ESTILISTA_ID = 2L;
    private static final Long OTRO_ESTILISTA_ID = 9L;
    private static final Long CITA_ID = 10L;

    private RepositorioCita repositorioCita;
    private CitaService citaService;

    @BeforeEach
    void preparar() {
        repositorioCita = mock(RepositorioCita.class);
        citaService = new CitaService(
                repositorioCita,
                mock(RepositorioAgenda.class),
                mock(RepositorioServicio.class),
                mock(RepositorioEstilista.class),
                mock(RepositorioCliente.class),
                mock(GestorProduccion.class),
                mock(GestorHorario.class));
    }

    private static Cita citaConEstado(EstadoCita estado) {
        Servicio servicio = new Servicio();
        servicio.setId(1L);
        servicio.setNombre("Corte");

        Estilista estilista = new Estilista();
        estilista.setId(ESTILISTA_ID);
        estilista.setNombre("Ana");

        Cliente cliente = new Cliente();
        cliente.setId(3L);
        cliente.setNombre("Carlos");

        Agenda agenda = new Agenda();
        agenda.setEstilista(estilista);
        agenda.setFecha(LocalDate.now().plusDays(1));

        Cita cita = new Cita();
        cita.setId(CITA_ID);
        cita.setServicio(servicio);
        cita.setAgenda(agenda);
        cita.setCliente(cliente);
        cita.setHoraInicio(LocalTime.of(10, 0));
        cita.setHoraFin(LocalTime.of(10, 30));
        cita.setCosto(new BigDecimal("20.00"));
        cita.setEstado(estado);
        return cita;
    }

    private void prepararCita(EstadoCita estado) {
        Cita cita = citaConEstado(estado);
        when(repositorioCita.buscarDetallePorId(CITA_ID)).thenReturn(Optional.of(cita));
        when(repositorioCita.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void adminCancelaUnaCitaPendiente() {
        prepararCita(EstadoCita.PENDIENTE);

        CitaRespuesta respuesta = citaService.cancelar(CITA_ID, 99L, Rol.ADMIN);

        assertEquals("CANCELADA", respuesta.estado());
        verify(repositorioCita).save(any(Cita.class));
    }

    @Test
    void adminCancelaUnaCitaConfirmadaDeCualquierEstilista() {
        prepararCita(EstadoCita.CONFIRMADA);

        CitaRespuesta respuesta = citaService.cancelar(CITA_ID, 99L, Rol.ADMIN);

        assertEquals("CANCELADA", respuesta.estado());
    }

    @Test
    void personalCancelaUnaCitaDeSuPropiaAgenda() {
        prepararCita(EstadoCita.CONFIRMADA);

        CitaRespuesta respuesta = citaService.cancelar(CITA_ID, ESTILISTA_ID, Rol.PERSONAL);

        assertEquals("CANCELADA", respuesta.estado());
    }

    @Test
    void personalNoPuedeCancelarUnaCitaDeOtraAgenda() {
        prepararCita(EstadoCita.CONFIRMADA);

        ExcepcionReglaNegocio ex = assertThrows(ExcepcionReglaNegocio.class,
                () -> citaService.cancelar(CITA_ID, OTRO_ESTILISTA_ID, Rol.PERSONAL));

        assertEquals("FORBIDDEN", ex.getCodigo());
        verify(repositorioCita, never()).save(any(Cita.class));
    }

    @Test
    void rechazaCancelarUnaCitaYaCancelada() {
        prepararCita(EstadoCita.CANCELADA);

        ExcepcionReglaNegocio ex = assertThrows(ExcepcionReglaNegocio.class,
                () -> citaService.cancelar(CITA_ID, 99L, Rol.ADMIN));

        assertEquals("ALREADY_CANCELLED", ex.getCodigo());
        verify(repositorioCita, never()).save(any(Cita.class));
    }

    @Test
    void rechazaCancelarUnaCitaCompletada() {
        prepararCita(EstadoCita.COMPLETADA);

        ExcepcionReglaNegocio ex = assertThrows(ExcepcionReglaNegocio.class,
                () -> citaService.cancelar(CITA_ID, 99L, Rol.ADMIN));

        assertEquals("NOT_CANCELLABLE", ex.getCodigo());
        verify(repositorioCita, never()).save(any(Cita.class));
    }

    @Test
    void rechazaCancelarUnaCitaQueNoExiste() {
        when(repositorioCita.buscarDetallePorId(CITA_ID)).thenReturn(Optional.empty());

        assertThrows(ExcepcionRecursoNoEncontrado.class,
                () -> citaService.cancelar(CITA_ID, 99L, Rol.ADMIN));

        verify(repositorioCita, never()).save(any(Cita.class));
    }
}
