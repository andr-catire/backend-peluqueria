package peluqueria.citas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import peluqueria.clientes.Cliente;
import peluqueria.clientes.RepositorioCliente;
import peluqueria.excepcion.ExcepcionReglaNegocio;
import peluqueria.horario.GestorHorario;
import peluqueria.personal.Estilista;
import peluqueria.personal.RepositorioEstilista;
import peluqueria.produccion.GestorProduccion;
import peluqueria.servicios.RepositorioServicio;
import peluqueria.servicios.Servicio;

/** Pruebas unitarias de verificación de citas vencidas y registro en producción. */
class PruebasVerificarCita {

    private static final ZoneId ZONA = ZoneId.of("America/Caracas");

    private RepositorioCita repositorioCita;
    private GestorProduccion gestorProduccion;
    private CitaService citaService;

    @BeforeEach
    void preparar() {
        repositorioCita = mock(RepositorioCita.class);
        gestorProduccion = mock(GestorProduccion.class);
        citaService = new CitaService(
                repositorioCita,
                mock(RepositorioAgenda.class),
                mock(RepositorioServicio.class),
                mock(RepositorioEstilista.class),
                mock(RepositorioCliente.class),
                gestorProduccion,
                mock(GestorHorario.class));
    }

    private static Cita citaConFecha(LocalDate fecha, LocalTime inicio, LocalTime fin, EstadoCita estado) {
        Servicio servicio = new Servicio();
        servicio.setId(1L);
        servicio.setNombre("Corte");

        Estilista estilista = new Estilista();
        estilista.setId(2L);
        estilista.setNombre("Ana");

        Cliente cliente = new Cliente();
        cliente.setId(3L);
        cliente.setNombre("Carlos");

        Agenda agenda = new Agenda();
        agenda.setEstilista(estilista);
        agenda.setFecha(fecha);

        Cita cita = new Cita();
        cita.setId(10L);
        cita.setServicio(servicio);
        cita.setAgenda(agenda);
        cita.setCliente(cliente);
        cita.setHoraInicio(inicio);
        cita.setHoraFin(fin);
        cita.setCosto(new BigDecimal("20.00"));
        cita.setEstado(estado);
        return cita;
    }

    @Test
    void marcaComoRealizadaYRegistraProduccionCuandoYaPasoHoraFin() {
        Cita cita = citaConFecha(
                LocalDate.now(ZONA).minusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                EstadoCita.CONFIRMADA);
        when(repositorioCita.buscarDetallePorId(10L)).thenReturn(Optional.of(cita));
        when(repositorioCita.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

        CitaRespuesta respuesta = citaService.verificarCita(10L, AccionVerificacionCita.REALIZADA);

        assertEquals("COMPLETADA", respuesta.estado());
        verify(gestorProduccion).registrarDesdeCita(eq(10L), any(), anyString(), any(), any());
    }

    @Test
    void marcaComoNoAsistioSinRegistrarProduccion() {
        Cita cita = citaConFecha(
                LocalDate.now(ZONA).minusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                EstadoCita.PENDIENTE);
        when(repositorioCita.buscarDetallePorId(10L)).thenReturn(Optional.of(cita));
        when(repositorioCita.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

        CitaRespuesta respuesta = citaService.verificarCita(10L, AccionVerificacionCita.NO_ASISTIO);

        assertEquals("NO_ASISTIO", respuesta.estado());
        verify(gestorProduccion, never()).registrarDesdeCita(any(), any(), any(), any(), any());
    }

    @Test
    void rechazaVerificarCitaQueAunNoTermina() {
        Cita cita = citaConFecha(
                LocalDate.now(ZONA).plusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                EstadoCita.CONFIRMADA);
        when(repositorioCita.buscarDetallePorId(10L)).thenReturn(Optional.of(cita));

        ExcepcionReglaNegocio ex = assertThrows(ExcepcionReglaNegocio.class,
                () -> citaService.verificarCita(10L, AccionVerificacionCita.REALIZADA));

        assertEquals("APPOINTMENT_NOT_FINISHED", ex.getCodigo());
        verify(gestorProduccion, never()).registrarDesdeCita(any(), any(), any(), any(), any());
    }
}
