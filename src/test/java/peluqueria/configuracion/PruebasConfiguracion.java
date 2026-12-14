package peluqueria.configuracion;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import peluqueria.excepcion.ManejadorGlobalExcepciones;
import peluqueria.horario.GestorHorario;
import peluqueria.horario.PropiedadesHorario;
import peluqueria.seguridad.ConfiguracionSeguridad;
import peluqueria.seguridad.ConfiguracionSeguridadMetodos;
import peluqueria.seguridad.FiltroAutenticacionJwt;
import peluqueria.seguridad.ServicioJwt;
import peluqueria.usuarios.RepositorioUsuario;

/** La configuracion de la peluqueria es publica: la consultan las vistas sin sesion. */
@WebMvcTest(ControladorConfiguracion.class)
@Import({
        ConfiguracionSeguridad.class,
        ConfiguracionSeguridadMetodos.class,
        ManejadorGlobalExcepciones.class,
        FiltroAutenticacionJwt.class,
        ServicioJwt.class
})
@TestPropertySource(properties = {
        "app.frontend-url=http://localhost:5173",
        "app.jwt.secret=secreto_de_prueba_para_tests_unitarios_123456789",
        "app.telefono-peluqueria=0212-5551234"
})
class PruebasConfiguracion {

    private static final ZoneId ZONA = ZoneId.of("America/Caracas");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GestorHorario gestorHorario;

    @MockitoBean
    private RepositorioUsuario repositorioUsuario;

    private void horarioDeNueveASeis() {
        when(gestorHorario.actual())
                .thenReturn(new PropiedadesHorario(ZONA, LocalTime.of(9, 0), LocalTime.of(18, 0), 0));
    }

    @Test
    void devuelveLaConfiguracionSinSesion() throws Exception {
        horarioDeNueveASeis();

        mockMvc.perform(get("/api/configuracion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombrePeluqueria").value("Peluquer\u00eda"))
                .andExpect(jsonPath("$.telefono").value("0212-5551234"))
                .andExpect(jsonPath("$.moneda").value("Bs."))
                .andExpect(jsonPath("$.horaApertura").value("09:00:00"))
                .andExpect(jsonPath("$.horaCierre").value("18:00:00"))
                .andExpect(jsonPath("$.horarioAtencion")
                        .value("Lunes a s\u00e1bado, 09:00 a 18:00"));
    }

    @Test
    void reflejaElHorarioVigenteDelSalon() throws Exception {
        when(gestorHorario.actual())
                .thenReturn(new PropiedadesHorario(ZONA, LocalTime.of(8, 30), LocalTime.of(20, 0), 0));

        mockMvc.perform(get("/api/configuracion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horaApertura").value("08:30:00"))
                .andExpect(jsonPath("$.horaCierre").value("20:00:00"))
                .andExpect(jsonPath("$.horarioAtencion")
                        .value("Lunes a s\u00e1bado, 08:30 a 20:00"));
    }
}
