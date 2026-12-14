package peluqueria.citas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import peluqueria.clientes.Cliente;
import peluqueria.clientes.RepositorioCliente;
import peluqueria.personal.Estilista;
import peluqueria.personal.RepositorioEstilista;
import peluqueria.servicios.RepositorioServicio;
import peluqueria.servicios.Servicio;
import peluqueria.usuarios.RepositorioUsuario;
import peluqueria.usuarios.Rol;
import peluqueria.usuarios.Usuario;

/**
 * Pruebas de integración de "Modificar la cita": pasan por Spring Security, el controlador,
 * el servicio y H2, sin mocks.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PruebasModificarCitaIntegration {

    private static final String ADMIN = "admin@test.com";
    private static final String LUIS = "luis@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RepositorioCita repositorioCita;

    @Autowired
    private RepositorioAgenda repositorioAgenda;

    @Autowired
    private RepositorioEstilista repositorioEstilista;

    @Autowired
    private RepositorioServicio repositorioServicio;

    @Autowired
    private RepositorioCliente repositorioCliente;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    private Servicio corte;
    private Estilista luis;
    private Cliente ana;
    private Cita cita;
    private LocalDate dia;

    @BeforeEach
    void preparar() {
        corte = new Servicio();
        corte.setNombre("Corte");
        corte.setCosto(new BigDecimal("10.00"));
        corte.setDuracionMinutos(30);
        repositorioServicio.save(corte);

        luis = crearEstilista(LUIS, "Luis Gómez");
        luis.getServicios().add(corte);
        repositorioEstilista.save(luis);

        ana = new Cliente();
        ana.setNombre("Ana Pérez");
        ana.setEmail("ana@test.com");
        ana.setPassword("secreto");
        ana.setCedula("V-12345678");
        ana.setTelefono("0414-1234567");
        repositorioCliente.save(ana);

        Usuario admin = new Usuario();
        admin.setNombre("Administrador");
        admin.setEmail(ADMIN);
        admin.setPassword("secreto");
        admin.setRol(Rol.ADMIN);
        repositorioUsuario.save(admin);

        dia = proximoDiaHabil();

        Agenda agenda = new Agenda();
        agenda.setEstilista(luis);
        agenda.setFecha(dia);
        repositorioAgenda.save(agenda);

        cita = new Cita();
        cita.setAgenda(agenda);
        cita.setCliente(ana);
        cita.setServicio(corte);
        cita.setHoraInicio(LocalTime.of(9, 0));
        cita.setHoraFin(LocalTime.of(9, 30));
        cita.setCosto(corte.getCosto());
        cita.setEstado(EstadoCita.CONFIRMADA);
        repositorioCita.save(cita);
    }

    private static LocalDate proximoDiaHabil() {
        LocalDate fecha = LocalDate.now().plusDays(1);
        while (fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            fecha = fecha.plusDays(1);
        }
        return fecha;
    }

    private Estilista crearEstilista(String email, String nombre) {
        Estilista estilista = new Estilista();
        estilista.setNombre(nombre);
        estilista.setEmail(email);
        estilista.setPassword("secreto");
        return estilista;
    }

    private String cuerpo(LocalDate fecha, LocalTime hora, Long estilistaId) {
        return """
                {"fecha":"%s","horaInicio":"%s","estilistaId":%d}
                """.formatted(fecha, hora, estilistaId);
    }

    @Test
    void mueveLaCitaYDevuelveElCambio() throws Exception {
        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user(ADMIN).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(11, 0), luis.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(cita.getId()))
                .andExpect(jsonPath("$.fecha").value(dia.toString()))
                .andExpect(jsonPath("$.horaInicio").value("11:00:00"))
                .andExpect(jsonPath("$.horaFin").value("11:30:00"))
                .andExpect(jsonPath("$.estilistaId").value(luis.getId()));

        Cita actualizada = repositorioCita.findById(cita.getId()).orElseThrow();
        assertEquals(LocalTime.of(11, 0), actualizada.getHoraInicio());
        assertEquals(dia, actualizada.getAgenda().getFecha());
    }

    @Test
    void reasignaLaCitaAOtroEstilistaYCreaSuAgenda() throws Exception {
        Estilista paola = crearEstilista("paola@test.com", "Paola Rivas");
        paola.getServicios().add(corte);
        repositorioEstilista.save(paola);

        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user(ADMIN).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(12, 0), paola.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estilistaId").value(paola.getId()));

        Cita actualizada = repositorioCita.findById(cita.getId()).orElseThrow();
        assertEquals(paola.getId(), actualizada.getAgenda().getEstilista().getId());
        assertNotNull(repositorioAgenda.findByEstilistaIdAndFecha(paola.getId(), dia).orElse(null));
    }

    @Test
    void permiteAlPersonalMoverSuPropiaCita() throws Exception {
        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user(LUIS).roles("PERSONAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(13, 0), luis.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estilistaId").value(luis.getId()))
                .andExpect(jsonPath("$.horaInicio").value("13:00:00"));
    }

    @Test
    void exigeSesionParaModificarUnaCita() throws Exception {
        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(11, 0), luis.getId())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void rechazaElChoqueConOtraCitaDelMismoEstilista() throws Exception {
        Cita ocupada = new Cita();
        ocupada.setAgenda(cita.getAgenda());
        ocupada.setCliente(ana);
        ocupada.setServicio(corte);
        ocupada.setHoraInicio(LocalTime.of(11, 0));
        ocupada.setHoraFin(LocalTime.of(11, 30));
        ocupada.setCosto(corte.getCosto());
        ocupada.setEstado(EstadoCita.CONFIRMADA);
        repositorioCita.save(ocupada);

        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user(ADMIN).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(11, 0), luis.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("STYLIST_BUSY"));
    }

    @Test
    void rechazaElChoqueConOtraCitaDelMismoCliente() throws Exception {
        Estilista paola = crearEstilista("paola@test.com", "Paola Rivas");
        paola.getServicios().add(corte);
        repositorioEstilista.save(paola);

        Agenda agendaPaola = new Agenda();
        agendaPaola.setEstilista(paola);
        agendaPaola.setFecha(dia);
        repositorioAgenda.save(agendaPaola);

        Cita otra = new Cita();
        otra.setAgenda(agendaPaola);
        otra.setCliente(ana);
        otra.setServicio(corte);
        otra.setHoraInicio(LocalTime.of(11, 0));
        otra.setHoraFin(LocalTime.of(11, 30));
        otra.setCosto(corte.getCosto());
        otra.setEstado(EstadoCita.CONFIRMADA);
        repositorioCita.save(otra);

        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user(ADMIN).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(11, 0), luis.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CLIENT_BUSY"));
    }

    @Test
    void rechazaMoverUnaCitaCancelada() throws Exception {
        cita.setEstado(EstadoCita.CANCELADA);
        repositorioCita.save(cita);

        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user(ADMIN).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(11, 0), luis.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("NOT_MODIFIABLE"));
    }

    @Test
    void rechazaAlPersonalMoverUnaCitaAjena() throws Exception {
        Estilista pedro = crearEstilista("pedro@test.com", "Pedro Silva");
        repositorioEstilista.save(pedro);

        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user("pedro@test.com").roles("PERSONAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(11, 0), pedro.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void permiteAlClienteMoverSuPropiaCita() throws Exception {
        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user("ana@test.com").roles("CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(14, 0), luis.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horaInicio").value("14:00:00"))
                .andExpect(jsonPath("$.clienteId").value(ana.getId()));
    }

    @Test
    void rechazaAlClienteMoverUnaCitaAjena() throws Exception {
        Cliente beto = new Cliente();
        beto.setNombre("Beto Ruiz");
        beto.setEmail("beto@test.com");
        beto.setPassword("secreto");
        beto.setCedula("V-87654321");
        beto.setTelefono("0414-7654321");
        repositorioCliente.save(beto);

        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user("beto@test.com").roles("CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(dia, LocalTime.of(14, 0), luis.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void rechazaUnaFechaPasadaAntesDeTocarLaBase() throws Exception {
        mockMvc.perform(put("/api/citas/{id}", cita.getId())
                        .with(user(ADMIN).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(LocalDate.now().minusDays(1), LocalTime.of(11, 0), luis.getId())))
                .andExpect(status().isBadRequest());

        Cita sinCambios = repositorioCita.findById(cita.getId()).orElseThrow();
        assertEquals(LocalTime.of(9, 0), sinCambios.getHoraInicio());
    }

    @Test
    void modificarRespondeMuyPorDebajoDelLimiteDeDosSegundos() throws Exception {
        String datos = cuerpo(dia, LocalTime.of(11, 0), luis.getId());

        // Calentamiento para que el primer request no pague la inicialización de Jackson y JPA.
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(put("/api/citas/{id}", cita.getId())
                    .with(user(ADMIN).roles("ADMIN"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(datos));
        }

        int repeticiones = 10;
        long inicio = System.nanoTime();
        for (int i = 0; i < repeticiones; i++) {
            mockMvc.perform(put("/api/citas/{id}", cita.getId())
                            .with(user(ADMIN).roles("ADMIN"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(datos))
                    .andExpect(status().isOk());
        }
        long promedioMs = (System.nanoTime() - inicio) / 1_000_000 / repeticiones;
        System.out.printf(
                "[rendimiento] PUT /api/citas/{id}: %d ms en promedio sobre %d repeticiones%n",
                promedioMs, repeticiones);

        assertTrue(promedioMs < 2000,
                "Modificar una cita tardó " + promedioMs + " ms en promedio (máximo aceptado: 2000 ms).");
    }
}
