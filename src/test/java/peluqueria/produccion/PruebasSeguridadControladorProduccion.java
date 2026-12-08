package peluqueria.produccion;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import peluqueria.excepcion.ManejadorGlobalExcepciones;
import peluqueria.seguridad.ConfiguracionSeguridad;
import peluqueria.seguridad.ConfiguracionSeguridadMetodos;
import peluqueria.seguridad.FiltroAutenticacionJwt;
import peluqueria.seguridad.ServicioJwt;
import peluqueria.usuarios.RepositorioUsuario;

/** Pruebas de seguridad para los reportes de producción: exclusivos de ADMIN. */
@WebMvcTest(ControladorProduccion.class)
@Import({
        ConfiguracionSeguridad.class,
        ConfiguracionSeguridadMetodos.class,
        ManejadorGlobalExcepciones.class,
        FiltroAutenticacionJwt.class
})
@TestPropertySource(properties = "app.frontend-url=http://localhost:5173")
class PruebasSeguridadControladorProduccion {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GestorProduccion gestorProduccion;

    @MockitoBean
    private ServicioJwt servicioJwt;

    @MockitoBean
    private RepositorioUsuario repositorioUsuario;

    @Test
    void sinSesionNoPuedeConsultarProduccion() throws Exception {
        mockMvc.perform(get("/api/produccion/resumen"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "PERSONAL")
    void unEstilistaNoPuedeConsultarProduccion() throws Exception {
        mockMvc.perform(get("/api/produccion/resumen"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void unAdministradorConsultaElResumen() throws Exception {
        when(gestorProduccion.obtenerResumen(PeriodoReporte.HOY, null)).thenReturn(
                new ResumenProduccionRespuesta(
                        "HOY",
                        LocalDate.of(2026, 12, 7),
                        LocalDate.of(2026, 12, 7),
                        2L,
                        2L,
                        new BigDecimal("45.00"),
                        List.of()));

        mockMvc.perform(get("/api/produccion/resumen").param("periodo", "HOY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodo").value("HOY"))
                .andExpect(jsonPath("$.totalCitasRealizadas").value(2))
                .andExpect(jsonPath("$.totalGenerado").value(45.00));
    }
}
