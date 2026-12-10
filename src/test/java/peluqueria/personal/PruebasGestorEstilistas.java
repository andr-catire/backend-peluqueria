package peluqueria.personal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import peluqueria.excepcion.ExcepcionRecursoNoEncontrado;
import peluqueria.excepcion.ExcepcionReglaNegocio;
import peluqueria.usuarios.Rol;
import peluqueria.servicios.Servicio;
import peluqueria.servicios.RepositorioServicio;
import peluqueria.usuarios.RepositorioUsuario;
/** Pruebas de las reglas de negocio de alta, listado y desactivación de estilistas. */
class PruebasGestorEstilistas {

    private RepositorioUsuario repositorioUsuario;
    private RepositorioEstilista repositorioEstilista;
    private RepositorioServicio repositorioServicio;
    private PasswordEncoder passwordEncoder;
    private GestorEstilistas gestor;

    @BeforeEach
    void preparar() {
        repositorioUsuario = mock(RepositorioUsuario.class);
        repositorioEstilista = mock(RepositorioEstilista.class);
        repositorioServicio = mock(RepositorioServicio.class);
        passwordEncoder = mock(PasswordEncoder.class);
        gestor = new GestorEstilistas(
                repositorioUsuario, repositorioEstilista, repositorioServicio, passwordEncoder);
    }

    private static Servicio servicio(Long id, String nombre, boolean activo) {
        Servicio servicio = new Servicio();
        servicio.setId(id);
        servicio.setNombre(nombre);
        servicio.setCosto(new BigDecimal("20.00"));
        servicio.setDuracionMinutos(30);
        servicio.setActivo(activo);
        return servicio;
    }

    private static Estilista estilista(Long id, String nombre, boolean activo, Servicio... servicios) {
        Estilista estilista = new Estilista();
        estilista.setId(id);
        estilista.setNombre(nombre);
        estilista.setEmail(nombre.toLowerCase() + "@correo.com");
        estilista.setRol(Rol.PERSONAL);
        estilista.setActivo(activo);
        estilista.setServicios(Set.of(servicios));
        return estilista;
    }

    @Test
    void creaUnEstilistaActivoConLaContrasenaCifrada() {
        when(repositorioUsuario.existsByEmailIgnoreCase("luis@correo.com")).thenReturn(false);
        when(repositorioServicio.findAllById(Set.of(1L)))
                .thenReturn(List.of(servicio(1L, "Corte", true)));
        when(passwordEncoder.encode("secreta123")).thenReturn("hash-bcrypt");
        when(repositorioEstilista.save(any(Estilista.class))).thenAnswer(invocacion -> {
            Estilista guardado = invocacion.getArgument(0);
            guardado.setId(10L);
            return guardado;
        });

        EstilistaRespuesta respuesta = gestor.crear(
                new EstilistaRequest(" Luis ", "Luis@Correo.com ", "secreta123", Set.of(1L)),
                "admin@correo.com");

        ArgumentCaptor<Estilista> captor = ArgumentCaptor.forClass(Estilista.class);
        verify(repositorioEstilista).save(captor.capture());
        Estilista guardado = captor.getValue();

        assertEquals("Luis", guardado.getNombre());
        assertEquals("luis@correo.com", guardado.getEmail());
        assertEquals("hash-bcrypt", guardado.getPassword());
        assertEquals(Rol.PERSONAL, guardado.getRol());
        assertTrue(guardado.isActivo());
        assertEquals(1, guardado.getServicios().size());
        assertEquals(10L, respuesta.id());
        assertEquals(Rol.PERSONAL, respuesta.rol());
    }

    @Test
    void rechazaUnCorreoYaRegistrado() {
        when(repositorioUsuario.existsByEmailIgnoreCase("luis@correo.com")).thenReturn(true);

        ExcepcionReglaNegocio excepcion = assertThrows(ExcepcionReglaNegocio.class,
                () -> gestor.crear(
                        new EstilistaRequest("Luis", "luis@correo.com", "secreta123", Set.of(1L)),
                        "admin@correo.com"));

        assertEquals("EMAIL_TAKEN", excepcion.getCodigo());
        assertEquals(HttpStatus.CONFLICT, excepcion.getStatus());
        verify(repositorioEstilista, never()).save(any());
    }

    @Test
    void rechazaUnServicioInexistente() {
        when(repositorioUsuario.existsByEmailIgnoreCase("luis@correo.com")).thenReturn(false);
        when(repositorioServicio.findAllById(Set.of(1L, 99L)))
                .thenReturn(List.of(servicio(1L, "Corte", true)));

        ExcepcionRecursoNoEncontrado excepcion = assertThrows(ExcepcionRecursoNoEncontrado.class,
                () -> gestor.crear(
                        new EstilistaRequest("Luis", "luis@correo.com", "secreta123", Set.of(1L, 99L)),
                        "admin@correo.com"));

        assertTrue(excepcion.getMessage().contains("99"));
    }

    @Test
    void rechazaUnServicioInactivo() {
        when(repositorioUsuario.existsByEmailIgnoreCase("luis@correo.com")).thenReturn(false);
        when(repositorioServicio.findAllById(Set.of(1L)))
                .thenReturn(List.of(servicio(1L, "Corte", false)));

        ExcepcionReglaNegocio excepcion = assertThrows(ExcepcionReglaNegocio.class,
                () -> gestor.crear(
                        new EstilistaRequest("Luis", "luis@correo.com", "secreta123", Set.of(1L)),
                        "admin@correo.com"));

        assertEquals("INACTIVE_SERVICE", excepcion.getCodigo());
    }

    @Test
    void noDesactivaSiTieneCitasFuturas() {
        Estilista estilista = estilista(5L, "marta", true, servicio(1L, "Corte", true));
        when(repositorioEstilista.findById(5L)).thenReturn(Optional.of(estilista));
        when(repositorioEstilista.contarCitasPendientes(eq(5L), any(), any(LocalDate.class)))
                .thenReturn(1L);

        ExcepcionReglaNegocio excepcion = assertThrows(ExcepcionReglaNegocio.class,
                () -> gestor.desvincularEstilista(5L, "admin@correo.com"));

        assertEquals("PENDING_APPOINTMENTS", excepcion.getCodigo());
        assertTrue(estilista.isActivo());
        verify(repositorioEstilista, never()).save(any());
    }

    @Test
    void desactivaSinCambiarElRolNiEliminarServicios() {
        Estilista estilista = estilista(5L, "marta", true, servicio(1L, "Corte", true));
        when(repositorioEstilista.findById(5L)).thenReturn(Optional.of(estilista));
        when(repositorioEstilista.contarCitasPendientes(eq(5L), any(), any(LocalDate.class)))
                .thenReturn(0L);

        gestor.desvincularEstilista(5L, "admin@correo.com");

        assertFalse(estilista.isActivo());
        assertEquals(Rol.PERSONAL, estilista.getRol());
        assertEquals(1, estilista.getServicios().size());
        verify(repositorioEstilista).save(estilista);
    }

    @Test
    void listaEstilistasActivosConSusServicios() {
        Estilista marta = estilista(5L, "marta", true, servicio(1L, "Corte", true));
        Estilista luis = estilista(6L, "luis", true, servicio(2L, "Tinte", true));
        when(repositorioEstilista.findByActivoTrueOrderByNombreAsc())
                .thenReturn(List.of(luis, marta));

        List<EstilistaRespuesta> respuesta = gestor.listar();

        assertEquals(List.of("luis", "marta"),
                respuesta.stream().map(EstilistaRespuesta::nombre).toList());
        assertEquals(1, respuesta.getFirst().servicios().size());
    }

    @Test
    void consultaImpactoDeEliminacionConCitasYServiciosSinPersonal() {
        Estilista marta = estilista(5L, "Marta", true, servicio(1L, "Corte", true));
        when(repositorioEstilista.findById(5L)).thenReturn(Optional.of(marta));
        when(repositorioEstilista.contarCitasPendientes(eq(5L), any(), any(LocalDate.class))).thenReturn(3L);
        when(repositorioEstilista.contarCitasTotales(5L)).thenReturn(7L);
        when(repositorioEstilista.buscarServiciosQueQuedarianSinEstilistas(5L))
                .thenReturn(List.of("Corte"));

        ImpactoEliminacionEstilistaRespuesta impacto = gestor.obtenerImpactoEliminacion(5L);

        assertEquals(5L, impacto.id());
        assertEquals("Marta", impacto.nombre());
        assertEquals(3L, impacto.citasPendientes());
        assertEquals(7L, impacto.citasTotales());
        assertEquals(List.of("Corte"), impacto.serviciosSinEstilistas());
    }

    @Test
    void eliminaDefinitivamenteAlEstilistaYCitasAgendasAsistenciasYServicios() {
        Estilista marta = estilista(5L, "Marta", true, servicio(1L, "Corte", true));
        when(repositorioEstilista.findById(5L)).thenReturn(Optional.of(marta));
        when(repositorioEstilista.contarCitasPendientes(eq(5L), any(), any(LocalDate.class))).thenReturn(2L);
        when(repositorioEstilista.contarCitasTotales(5L)).thenReturn(9L);
        when(repositorioEstilista.buscarServiciosQueQuedarianSinEstilistas(5L))
                .thenReturn(List.of("Corte"));

        EliminacionEstilistaRespuesta respuesta = gestor.eliminarDefinitivamente(5L, "admin@correo.com");

        assertEquals(5L, respuesta.id());
        assertEquals("Marta", respuesta.nombre());
        assertEquals(9L, respuesta.citasEliminadas());
        assertEquals(List.of("Corte"), respuesta.serviciosSinEstilistas());

        verify(repositorioEstilista).eliminarCitasPorEstilista(5L);
        verify(repositorioEstilista).eliminarAgendasPorEstilista(5L);
        verify(repositorioEstilista).eliminarAsistenciasPorEstilista(5L);
        verify(repositorioEstilista).desvincularDeServicios(5L);
        verify(repositorioEstilista).delete(marta);
    }

    @Test
    void lanza404SiNoExisteElEstilistaAEliminar() {
        when(repositorioEstilista.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ExcepcionRecursoNoEncontrado.class,
                () -> gestor.eliminarDefinitivamente(99L, "admin@correo.com"));
        verify(repositorioEstilista, never()).delete(any());
    }
}
