package peluqueria.personal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import peluqueria.excepcion.ExcepcionReglaNegocio;
import peluqueria.excepcion.ManejadorGlobalExcepciones;
import peluqueria.usuarios.Rol;
import peluqueria.seguridad.UsuarioActual;
/** Pruebas HTTP del alta de estilistas, sin base de datos ni seguridad real. */
class PruebasControladorEstilista {

    private GestorEstilistas gestorEstilistas;
    private MockMvc mockMvc;

    @BeforeEach
    void preparar() {
        gestorEstilistas = mock(GestorEstilistas.class);
        UsuarioActual usuarioActual = mock(UsuarioActual.class);
        when(usuarioActual.email()).thenReturn("admin@correo.com");
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ControladorEstilista(gestorEstilistas, usuarioActual))
                .setControllerAdvice(new ManejadorGlobalExcepciones())
                .build();
    }

    @Test
    void creaUnEstilistaYResponde201() throws Exception {
        when(gestorEstilistas.crear(any(), any())).thenReturn(
                new EstilistaRespuesta(10L, "Luis", "luis@correo.com", Rol.PERSONAL, List.of()));

        mockMvc.perform(post("/api/personal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Luis","email":"luis@correo.com",
                                 "password":"secreta123","serviciosIds":[1]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.rol").value("PERSONAL"));
    }

    @ParameterizedTest
    @MethodSource("cuerposInvalidos")
    void rechazaDatosInvalidosCon400(String cuerpo) throws Exception {
        mockMvc.perform(post("/api/personal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    static Stream<String> cuerposInvalidos() {
        String serviciosExcedidos = IntStream.rangeClosed(1, 51)
                .mapToObj(String::valueOf)
                .collect(Collectors.joining(","));

        return Stream.of(
                """
                {"nombre":"Luis","email":"luis@correo.com","password":"corta","serviciosIds":[1]}
                """,
                """
                {"nombre":"Luis","email":"no-es-correo","password":"secreta123","serviciosIds":[1]}
                """,
                """
                {"nombre":"Luis","email":"luis@correo.com","password":"secreta123","serviciosIds":[]}
                """,
                """
                {"nombre":"Luis","email":"luis@correo.com","password":"secreta123",
                 "serviciosIds":[%s]}
                """.formatted(serviciosExcedidos));
    }

    @Test
    void responde409CuandoElCorreoYaExiste() throws Exception {
        when(gestorEstilistas.crear(any(), any())).thenThrow(
                ExcepcionReglaNegocio.conflicto("EMAIL_TAKEN", "Ya existe una cuenta con ese correo."));

        mockMvc.perform(post("/api/personal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Luis","email":"luis@correo.com",
                                 "password":"secreta123","serviciosIds":[1]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("EMAIL_TAKEN"));
    }

    @Test
    void consultaImpactoDeEliminacionYResponde200() throws Exception {
        when(gestorEstilistas.obtenerImpactoEliminacion(5L)).thenReturn(
                new ImpactoEliminacionEstilistaRespuesta(5L, "Marta", 2L, 5L, List.of("Corte")));

        mockMvc.perform(get("/api/personal/5/impacto-eliminacion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.citasPendientes").value(2))
                .andExpect(jsonPath("$.serviciosSinEstilistas[0]").value("Corte"));
    }

    @Test
    void eliminaEstilistaDefinitivamenteYResponde200() throws Exception {
        when(gestorEstilistas.eliminarDefinitivamente(5L, "admin@correo.com")).thenReturn(
                new EliminacionEstilistaRespuesta(5L, "Marta", 2L, List.of("Corte")));

        mockMvc.perform(delete("/api/personal/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.citasEliminadas").value(2))
                .andExpect(jsonPath("$.serviciosSinEstilistas[0]").value("Corte"));
    }
}
