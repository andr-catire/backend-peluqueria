package peluqueria.produccion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import peluqueria.citas.Agenda;
import peluqueria.citas.Cita;
import peluqueria.servicios.Servicio;

/** Pruebas de registro idempotente y cálculo de métricas por periodo en GestorProduccion. */
class PruebasGestorProduccion {

    private RepositorioProduccion repositorioProduccion;
    private GestorProduccion gestor;

    @BeforeEach
    void preparar() {
        repositorioProduccion = mock(RepositorioProduccion.class);
        gestor = new GestorProduccion(repositorioProduccion);
    }

    @Test
    void registraProduccionConSnapshotDePrecioYFechaOriginal() {
        Servicio servicio = new Servicio();
        servicio.setId(4L);
        servicio.setNombre("Corte y Barba");

        Agenda agenda = new Agenda();
        agenda.setFecha(LocalDate.of(2026, 12, 5));

        Cita cita = new Cita();
        cita.setId(99L);
        cita.setServicio(servicio);
        cita.setAgenda(agenda);
        cita.setHoraInicio(LocalTime.of(14, 30));
        cita.setCosto(new BigDecimal("25.00"));

        when(repositorioProduccion.existsByCitaId(99L)).thenReturn(false);

        gestor.registrarDesdeCita(
                99L,
                servicio.getId(),
                servicio.getNombre(),
                cita.getCosto(),
                LocalDateTime.of(agenda.getFecha(), cita.getHoraInicio()));

        ArgumentCaptor<Produccion> captor = ArgumentCaptor.forClass(Produccion.class);
        verify(repositorioProduccion).save(captor.capture());
        Produccion guardado = captor.getValue();

        assertEquals(99L, guardado.getCitaId());
        assertEquals(4L, guardado.getServicioId());
        assertEquals("Corte y Barba", guardado.getServicioNombre());
        assertEquals(new BigDecimal("25.00"), guardado.getPrecioFinal());
        assertEquals(LocalDateTime.of(2026, 12, 5, 14, 30), guardado.getFechaRealizacion());
    }

    @Test
    void noDuplicaRegistroSiLaCitaYaFueRegistrada() {
        Cita cita = new Cita();
        cita.setId(99L);
        when(repositorioProduccion.existsByCitaId(99L)).thenReturn(true);

        gestor.registrarDesdeCita(99L, 4L, "Corte y Barba", new BigDecimal("25.00"),
                LocalDateTime.of(2026, 12, 5, 14, 30));

        verify(repositorioProduccion, never()).save(any());
    }

    @Test
    void calculaResumenSemanalYPorcentajesPorServicio() {
        LocalDate referencia = LocalDate.of(2026, 12, 9); // Miércoles
        LocalDateTime desdeEsperado = LocalDate.of(2026, 12, 7).atStartOfDay(); // Lunes
        LocalDateTime hastaEsperado = LocalDate.of(2026, 12, 14).atStartOfDay(); // Lunes siguiente

        when(repositorioProduccion.resumirTotales(eq(desdeEsperado), eq(hastaEsperado)))
                .thenReturn(List.<Object[]>of(new Object[]{3L, new BigDecimal("100.00")}));
        when(repositorioProduccion.resumirPorServicio(eq(desdeEsperado), eq(hastaEsperado)))
                .thenReturn(List.<Object[]>of(
                        new Object[]{1L, "Tinte", 1L, new BigDecimal("60.00")},
                        new Object[]{2L, "Corte", 2L, new BigDecimal("40.00")}));

        ResumenProduccionRespuesta resumen = gestor.obtenerResumen(PeriodoReporte.SEMANA, referencia);

        assertEquals("SEMANA", resumen.periodo());
        assertEquals(LocalDate.of(2026, 12, 7), resumen.desde());
        assertEquals(LocalDate.of(2026, 12, 13), resumen.hasta());
        assertEquals(3L, resumen.totalServiciosRealizados());
        assertEquals(new BigDecimal("100.00"), resumen.totalGenerado());
        assertEquals(2, resumen.servicios().size());
        assertEquals(60.0, resumen.servicios().getFirst().porcentajeParticipacion());
        assertEquals(40.0, resumen.servicios().getLast().porcentajeParticipacion());
    }
}
