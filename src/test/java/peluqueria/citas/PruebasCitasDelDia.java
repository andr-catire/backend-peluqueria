package peluqueria.citas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import peluqueria.clientes.Cliente;
import peluqueria.clientes.RepositorioCliente;
import peluqueria.horario.GestorHorario;
import peluqueria.personal.Estilista;
import peluqueria.personal.RepositorioEstilista;
import peluqueria.produccion.GestorProduccion;
import peluqueria.servicios.RepositorioServicio;
import peluqueria.servicios.Servicio;

/** Pruebas de la consulta de citas del día. */
class PruebasCitasDelDia {

    private RepositorioCita repositorioCita;
    private CitaService servicio;

    private Estilista luis;
    private Cliente ana;
    private Servicio corte;
    private LocalDate dia;

    @BeforeEach
    void preparar() {
        repositorioCita = mock(RepositorioCita.class);
        servicio = new CitaService(
                repositorioCita,
                mock(RepositorioAgenda.class),
                mock(RepositorioServicio.class),
                mock(RepositorioEstilista.class),
                mock(RepositorioCliente.class),
                mock(GestorProduccion.class),
                mock(GestorHorario.class));

        luis = new Estilista();
        luis.setId(2L);
        luis.setNombre("Luis Gómez");

        ana = new Cliente();
        ana.setId(5L);
        ana.setNombre("Ana Pérez");

        corte = new Servicio();
        corte.setId(1L);
        corte.setNombre("Corte");
        corte.setCosto(new BigDecimal("10.00"));
        corte.setDuracionMinutos(30);

        dia = LocalDate.now().plusDays(1);
    }

    private Cita cita(Long id, LocalTime inicio) {
        Agenda agenda = new Agenda();
        agenda.setId(10L + id);
        agenda.setEstilista(luis);
        agenda.setFecha(dia);

        Cita cita = new Cita();
        cita.setId(id);
        cita.setAgenda(agenda);
        cita.setCliente(ana);
        cita.setServicio(corte);
        cita.setHoraInicio(inicio);
        cita.setHoraFin(inicio.plusMinutes(30));
        cita.setCosto(corte.getCosto());
        cita.setEstado(EstadoCita.CONFIRMADA);
        return cita;
    }

    @Test
    void devuelveTodasLasCitasDelDiaCuandoNoSeFiltraPorEstilista() {
        Cita primera = cita(1L, LocalTime.of(10, 0));
        Cita segunda = cita(2L, LocalTime.of(11, 0));
        when(repositorioCita.buscarDelDia(dia, EstadoCita.CANCELADA)).thenReturn(List.of(primera, segunda));

        List<CitaRespuesta> respuesta = servicio.obtenerCitasDelDia(dia, null);

        assertEquals(2, respuesta.size());
        assertEquals("Ana Pérez", respuesta.get(0).clienteNombre());
        assertEquals("Corte", respuesta.get(0).servicioNombre());
        assertEquals(LocalTime.of(10, 0), respuesta.get(0).horaInicio());
        assertEquals("CONFIRMADA", respuesta.get(0).estado());
        assertEquals(dia, respuesta.get(0).fecha());
        verify(repositorioCita).buscarDelDia(dia, EstadoCita.CANCELADA);
    }

    @Test
    void filtraLasCitasCuandoSeIndicaUnEstilista() {
        when(repositorioCita.buscarDelDiaPorEstilista(2L, dia, EstadoCita.CANCELADA))
                .thenReturn(List.of(cita(3L, LocalTime.of(9, 0))));

        List<CitaRespuesta> respuesta = servicio.obtenerCitasDelDia(dia, 2L);

        assertEquals(1, respuesta.size());
        assertEquals(2L, respuesta.get(0).estilistaId());
        verify(repositorioCita).buscarDelDiaPorEstilista(2L, dia, EstadoCita.CANCELADA);
    }

    @Test
    void devuelveUnaListaVaciaSiElDiaNoTieneCitas() {
        when(repositorioCita.buscarDelDia(dia, EstadoCita.CANCELADA)).thenReturn(List.of());

        assertTrue(servicio.obtenerCitasDelDia(dia, null).isEmpty());
    }
}
