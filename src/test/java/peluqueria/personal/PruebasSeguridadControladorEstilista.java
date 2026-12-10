package peluqueria.personal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import peluqueria.seguridad.ConfiguracionSeguridad;
import peluqueria.seguridad.ConfiguracionSeguridadMetodos;
import peluqueria.excepcion.ManejadorGlobalExcepciones;
import peluqueria.usuarios.Rol;
import peluqueria.usuarios.RepositorioUsuario;
import peluqueria.seguridad.FiltroAutenticacionJwt;
import peluqueria.seguridad.ServicioJwt;
import peluqueria.seguridad.UsuarioActual;
/** Pruebas de acceso al alta y listado de personal con la seguridad real configurada. */
@WebMvcTest(ControladorEstilista.class)
@Import({
        ConfiguracionSeguridad.class,
        ConfiguracionSeguridadMetodos.class,
        ManejadorGlobalExcepciones.class,
        FiltroAutenticacionJwt.class
})
@TestPropertySource(properties = "app.frontend-url=http://localhost:5173")
class PruebasSeguridadControladorEstilista {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GestorEstilistas gestorEstilistas;

    @MockitoBean
    private UsuarioActual usuarioActual;

    @MockitoBean
    private ServicioJwt servicioJwt;

    @MockitoBean
    private RepositorioUsuario repositorioUsuario;

    @Test
    void sinSesionNoPuedeCrearNiListar() throws Exception {
        mockMvc.perform(post("/api/personal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Luis","email":"luis@correo.com",
                                 "password":"secreta123","serviciosIds":[1]}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/personal"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    void unClienteNoPuedeCrearNiListar() throws Exception {
        mockMvc.perform(post("/api/personal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Luis","email":"luis@correo.com",
                                 "password":"secreta123","serviciosIds":[1]}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/personal"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "PERSONAL")
    void unEstilistaNoPuedeCrearNiListar() throws Exception {
        mockMvc.perform(post("/api/personal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Luis","email":"luis@correo.com",
                                 "password":"secreta123","serviciosIds":[1]}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/personal"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void unAdministradorCreaYLista() throws Exception {
        when(usuarioActual.email()).thenReturn("admin@correo.com");
        when(gestorEstilistas.crear(any(), any())).thenReturn(
                new EstilistaRespuesta(10L, "Luis", "luis@correo.com", Rol.PERSONAL, List.of()));
        when(gestorEstilistas.listar()).thenReturn(List.of(
                new EstilistaRespuesta(10L, "Luis", "luis@correo.com", Rol.PERSONAL, List.of())));

        mockMvc.perform(post("/api/personal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Luis","email":"luis@correo.com",
                                 "password":"secreta123","serviciosIds":[1]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10));

        mockMvc.perform(get("/api/personal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Luis"));

        verify(gestorEstilistas).listar();
    }

    @Test
    @WithMockUser(roles = "PERSONAL")
    void unEstilistaNoPuedeConsultarImpactoNiEliminar() throws Exception {
        mockMvc.perform(get("/api/personal/5/impacto-eliminacion"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/personal/5"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void unAdministradorConsultaImpactoYElimina() throws Exception {
        when(usuarioActual.email()).thenReturn("admin@correo.com");
        when(gestorEstilistas.obtenerImpactoEliminacion(5L)).thenReturn(
                new ImpactoEliminacionEstilistaRespuesta(5L, "Marta", 1L, 1L, List.of()));
        when(gestorEstilistas.eliminarDefinitivamente(5L, "admin@correo.com")).thenReturn(
                new EliminacionEstilistaRespuesta(5L, "Marta", 1L, List.of()));

        mockMvc.perform(get("/api/personal/5/impacto-eliminacion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citasPendientes").value(1));

        mockMvc.perform(delete("/api/personal/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citasEliminadas").value(1));
    }
}
