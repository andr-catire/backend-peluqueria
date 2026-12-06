package peluqueria.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import peluqueria.excepcion.ExcepcionReglaNegocio;
/** Pruebas de las reglas de negocio de servicios. Usa un repositorio simulado. */
class PruebasGestorServicios {

    private RepositorioServicio repositorio;
    private GestorImagenes gestorImagenes;
    private GestorServicios servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(RepositorioServicio.class);
        gestorImagenes = mock(GestorImagenes.class);
        servicio = new GestorServicios(repositorio, gestorImagenes);
    }

    private static SolicitudServicio solicitud(String nombre, String costo, String duracion) {
        return new SolicitudServicio(nombre, new BigDecimal(costo), new BigDecimal(duracion), "Descripción");
    }

    @Test
    void creaNormalizaElNombreYGuardaActivo() {
        when(repositorio.findByNombreIgnoreCase("Corte de cabello")).thenReturn(Optional.empty());
        when(repositorio.save(any(Servicio.class))).thenAnswer(invocacion -> {
            Servicio guardado = invocacion.getArgument(0);
            guardado.setId(7L);
            return guardado;
        });

        ServicioRespuesta respuesta =
                servicio.crear(solicitud("  Corte   de cabello  ", "25.50", "45"));

        ArgumentCaptor<Servicio> captor = ArgumentCaptor.forClass(Servicio.class);
        verify(repositorio).save(captor.capture());
        Servicio guardado = captor.getValue();

        assertEquals("Corte de cabello", guardado.getNombre());
        assertEquals("Descripción", guardado.getDescripcion());
        assertEquals(0, new BigDecimal("25.50").compareTo(guardado.getCosto()));
        assertEquals(45, guardado.getDuracionMinutos());
        assertTrue(guardado.isActivo());
        assertEquals(7L, respuesta.id());
        assertEquals("Corte de cabello", respuesta.nombre());
        assertEquals("Descripción", respuesta.descripcion());
    }

    @Test
    void rechazaUnServicioActivoDuplicadoSinGuardar() {
        Servicio existente = new Servicio();
        existente.setId(1L);
        existente.setNombre("Corte de cabello");
        existente.setActivo(true);
        when(repositorio.findByNombreIgnoreCase("Corte de cabello")).thenReturn(Optional.of(existente));

        ExcepcionReglaNegocio excepcion = assertThrows(
                ExcepcionReglaNegocio.class,
                () -> servicio.crear(solicitud("Corte de cabello", "25.50", "45")));

        assertEquals("DUPLICATE", excepcion.getCodigo());
        assertEquals("Ya existe un servicio con ese nombre.", excepcion.getMessage());
        assertEquals(HttpStatus.CONFLICT, excepcion.getStatus());
        verify(repositorio, never()).save(any());
    }

    @Test
    void reactivaUnServicioInactivoYActualizaSusDatos() {
        Servicio existente = new Servicio();
        existente.setId(2L);
        existente.setNombre("Corte de cabello");
        existente.setDescripcion("Anterior");
        existente.setCosto(new BigDecimal("10.00"));
        existente.setDuracionMinutos(30);
        existente.setActivo(false);
        when(repositorio.findByNombreIgnoreCase("Corte de cabello")).thenReturn(Optional.of(existente));
        when(repositorio.save(any(Servicio.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        ServicioRespuesta respuesta =
                servicio.crear(solicitud("Corte de cabello", "25.50", "45"));

        assertTrue(existente.isActivo());
        assertEquals("Descripción", existente.getDescripcion());
        assertEquals(0, new BigDecimal("25.50").compareTo(existente.getCosto()));
        assertEquals(45, existente.getDuracionMinutos());
        assertEquals(2L, respuesta.id());
        verify(repositorio).save(existente);
    }

    @Test
    void guardaUnaDescripcionEnBlancoComoNull() {
        when(repositorio.findByNombreIgnoreCase("Corte de cabello")).thenReturn(Optional.empty());
        when(repositorio.save(any(Servicio.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        servicio.crear(new SolicitudServicio(
                "Corte de cabello", new BigDecimal("25.50"), new BigDecimal("45"), "   "));

        ArgumentCaptor<Servicio> captor = ArgumentCaptor.forClass(Servicio.class);
        verify(repositorio).save(captor.capture());
        assertNull(captor.getValue().getDescripcion());
    }

    @Test
    void listaSoloActivosOrdenadosPorNombre() {
        Servicio corte = new Servicio();
        corte.setId(1L);
        corte.setNombre("Corte");
        corte.setCosto(new BigDecimal("15.00"));
        corte.setDuracionMinutos(45);

        Servicio peinado = new Servicio();
        peinado.setId(2L);
        peinado.setNombre("Peinado");
        peinado.setCosto(new BigDecimal("10.00"));
        peinado.setDuracionMinutos(30);

        when(repositorio.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(corte, peinado));

        List<ServicioRespuesta> respuesta = servicio.listar();

        assertEquals(List.of("Corte", "Peinado"),
                respuesta.stream().map(ServicioRespuesta::nombre).toList());
        verify(repositorio).findByActivoTrueOrderByNombreAsc();
    }

    @Test
    void guardaLaImagenYDevuelveSuUrl() throws Exception {
        when(repositorio.findByNombreIgnoreCase("Corte")).thenReturn(Optional.empty());
        when(repositorio.save(any(Servicio.class))).thenAnswer(invocacion -> {
            Servicio guardado = invocacion.getArgument(0);
            if (guardado.getId() == null) {
                guardado.setId(9L);
            }
            return guardado;
        });

        org.springframework.web.multipart.MultipartFile imagen =
                mock(org.springframework.web.multipart.MultipartFile.class);
        when(imagen.isEmpty()).thenReturn(false);

        ServicioRespuesta respuesta = servicio.crear(
                new SolicitudServicio("Corte", new BigDecimal("20.00"), new BigDecimal("30"), null),
                imagen);

        verify(gestorImagenes).guardar(9L, imagen);
        assertEquals("/api/servicios/9/imagen", respuesta.imagenUrl());
    }

    private static Servicio servicioExistente(Long id, String nombre, boolean conImagen) {
        Servicio existente = new Servicio();
        existente.setId(id);
        existente.setNombre(nombre);
        existente.setDescripcion("Vieja");
        existente.setCosto(new BigDecimal("10.00"));
        existente.setDuracionMinutos(30);
        existente.setActivo(true);
        existente.setTieneImagen(conImagen);
        return existente;
    }

    @Test
    void modificaLosDatosYConservaLaImagenSiNoSeEnviaNada() throws Exception {
        Servicio existente = servicioExistente(7L, "Corte", true);
        when(repositorio.findById(7L)).thenReturn(Optional.of(existente));
        when(repositorio.findByNombreIgnoreCase("Corte premium")).thenReturn(Optional.empty());
        when(repositorio.save(any(Servicio.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        ServicioRespuesta respuesta = servicio.actualizar(
                7L, solicitud("  Corte premium  ", "30.00", "60"), null, false);

        assertEquals("Corte premium", existente.getNombre());
        assertEquals(0, new BigDecimal("30.00").compareTo(existente.getCosto()));
        assertEquals(60, existente.getDuracionMinutos());
        assertTrue(existente.isTieneImagen());
        assertEquals("Corte premium", respuesta.nombre());
        verify(gestorImagenes, never()).guardar(any(), any());
        verify(gestorImagenes, never()).eliminar(any());
    }

    @Test
    void rechazaRenombrarConElNombreDeOtroServicio() {
        Servicio existente = servicioExistente(7L, "Corte", false);
        Servicio otro = servicioExistente(9L, "Color", false);
        when(repositorio.findById(7L)).thenReturn(Optional.of(existente));
        when(repositorio.findByNombreIgnoreCase("Color")).thenReturn(Optional.of(otro));

        ExcepcionReglaNegocio excepcion = assertThrows(ExcepcionReglaNegocio.class,
                () -> servicio.actualizar(7L, solicitud("Color", "20.00", "30"), false));

        assertEquals("DUPLICATE", excepcion.getCodigo());
        assertEquals(HttpStatus.CONFLICT, excepcion.getStatus());
        verify(repositorio, never()).save(any());
    }

    @Test
    void permiteGuardarElMismoNombreDelPropioServicio() throws Exception {
        Servicio existente = servicioExistente(7L, "Corte", false);
        when(repositorio.findById(7L)).thenReturn(Optional.of(existente));
        when(repositorio.findByNombreIgnoreCase("Corte")).thenReturn(Optional.of(existente));
        when(repositorio.save(any(Servicio.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        ServicioRespuesta respuesta = servicio.actualizar(7L, solicitud("Corte", "27.00", "45"), false);

        assertEquals("Corte", respuesta.nombre());
        verify(gestorImagenes, never()).eliminar(any());
    }

    @Test
    void modificarUnServicioInexistenteDaNotFound() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        ExcepcionReglaNegocio excepcion = assertThrows(ExcepcionReglaNegocio.class,
                () -> servicio.actualizar(99L, solicitud("Corte", "20.00", "30"), false));

        assertEquals("NOT_FOUND", excepcion.getCodigo());
        assertEquals(HttpStatus.NOT_FOUND, excepcion.getStatus());
    }

    @Test
    void modificarUnServicioInactivoDaNotFound() {
        Servicio inactivo = servicioExistente(7L, "Corte", false);
        inactivo.setActivo(false);
        when(repositorio.findById(7L)).thenReturn(Optional.of(inactivo));

        ExcepcionReglaNegocio excepcion = assertThrows(ExcepcionReglaNegocio.class,
                () -> servicio.actualizar(7L, solicitud("Corte", "20.00", "30"), false));

        assertEquals("NOT_FOUND", excepcion.getCodigo());
    }

    @Test
    void eliminaLaImagenCuandoSePideSinEnviarOtra() throws Exception {
        Servicio existente = servicioExistente(7L, "Corte", true);
        when(repositorio.findById(7L)).thenReturn(Optional.of(existente));
        when(repositorio.findByNombreIgnoreCase("Corte")).thenReturn(Optional.of(existente));
        when(repositorio.save(any(Servicio.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        servicio.actualizar(7L, solicitud("Corte", "25.00", "45"), true);

        verify(gestorImagenes).eliminar(7L);
        assertEquals(false, existente.isTieneImagen());
    }

    @Test
    void eliminarBloqueaSiElServicioTieneCitas() {
        Servicio existente = servicioExistente(7L, "Corte", false);
        when(repositorio.findById(7L)).thenReturn(Optional.of(existente));
        when(repositorio.tieneCitas(7L)).thenReturn(true);

        ExcepcionReglaNegocio excepcion = assertThrows(ExcepcionReglaNegocio.class,
                () -> servicio.eliminar(7L));

        assertEquals("SERVICE_IN_USE", excepcion.getCodigo());
        assertEquals(HttpStatus.CONFLICT, excepcion.getStatus());
        verify(repositorio, never()).deleteById(any());
    }

    @Test
    void eliminarQuitaRelacionesImagenYRegistro() {
        Servicio existente = servicioExistente(7L, "Corte", true);
        when(repositorio.findById(7L)).thenReturn(Optional.of(existente));
        when(repositorio.tieneCitas(7L)).thenReturn(false);

        servicio.eliminar(7L);

        verify(repositorio).desvincularDeEstilistas(7L);
        verify(gestorImagenes).eliminar(7L);
        verify(repositorio).deleteById(7L);
    }

    @Test
    void eliminarUnServicioInexistenteDaNotFound() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        ExcepcionReglaNegocio excepcion = assertThrows(ExcepcionReglaNegocio.class,
                () -> servicio.eliminar(99L));

        assertEquals("NOT_FOUND", excepcion.getCodigo());
    }
}
