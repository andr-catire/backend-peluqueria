package peluqueria.citas;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
 * Pruebas de integración de "Consultar citas del día": pasan por Spring Security, el controlador,
 * el servicio y H2, sin mocks.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PruebasCitasDelDiaIntegration {

    private static final String ADMIN = "admin@test.com";
    private static final String LUIS = "luis@test.com";
    private static final String PAOLA = "paola@test.com";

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
    private Estilista paola;
    private Cliente ana;
    private Agenda agendaLuis;
    private Agenda agendaPaola;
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

        paola = crearEstilista(PAOLA, "Paola Rivas");
        paola.getServicios().add(corte);
        repositorioEstilista.save(paola);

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

        dia = proximoDiaHabil(LocalDate.now().plusDays(1));

        agendaLuis = crearAgenda(luis, dia);
        agendaPaola = crearAgenda(paola, dia);

        crearCita(agendaLuis, LocalTime.of(10, 0), EstadoCita.CONFIRMADA);
        crearCita(agendaPaola, LocalTime.of(11, 0), EstadoCita.PENDIENTE);
        // Cancelada: no debe aparecer en la consulta del día.
        crearCita(agendaLuis, LocalTime.of(12, 0), EstadoCita.CANCELADA);

        // Cita de otro día: tampoco debe aparecer.
        Agenda otroDia = crearAgenda(luis, dia.plusDays(1));
        crearCita(otroDia, LocalTime.of(10, 0), EstadoCita.CONFIRMADA);
    }

    private static LocalDate proximoDiaHabil(LocalDate fecha) {
        LocalDate resultado = fecha;
        while (resultado.getDayOfWeek() == DayOfWeek.SUNDAY) {
            resultado = resultado.plusDays(1);
        }
        return resultado;
    }

    private Estilista crearEstilista(String email, String nombre) {
        Estilista estilista = new Estilista();
        estilista.setNombre(nombre);
        estilista.setEmail(email);
        estilista.setPassword("secreto");
        return estilista;
    }

    private Agenda crearAgenda(Estilista estilista, LocalDate fecha) {
        Agenda agenda = new Agenda();
        agenda.setEstilista(estilista);
        agenda.setFecha(fecha);
        return repositorioAgenda.save(agenda);
    }

    private Cita crearCita(Agenda agenda, LocalTime inicio, EstadoCita estado) {
        Cita cita = new Cita();
        cita.setAgenda(agenda);
        cita.setCliente(ana);
        cita.setServicio(corte);
        cita.setHoraInicio(inicio);
        cita.setHoraFin(inicio.plusMinutes(30));
        cita.setCosto(corte.getCosto());
        cita.setEstado(estado);
        return repositorioCita.save(cita);
    }

    @Test
    void elAdminVeLasCitasDelDiaSinLasCanceladasNiLasDeOtrosDias() throws Exception {
        mockMvc.perform(get("/api/citas/del-dia")
                        .param("fecha", dia.toString())
                        .with(user(ADMIN).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].estilistaNombre").value("Luis Gómez"))
                .andExpect(jsonPath("$[0].horaInicio").value("10:00:00"))
                .andExpect(jsonPath("$[1].estilistaNombre").value("Paola Rivas"))
                .andExpect(jsonPath("$[1].clienteNombre").value("Ana Pérez"));
    }

    @Test
    void elAdminPuedeFiltrarLasCitasPorEstilista() throws Exception {
        mockMvc.perform(get("/api/citas/del-dia")
                        .param("fecha", dia.toString())
                        .param("estilistaId", paola.getId().toString())
                        .with(user(ADMIN).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].estilistaId").value(paola.getId()))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"));
    }

    @Test
    void elPersonalSoloVeSuPropiaAgendaAunquePidaLaDeOtro() throws Exception {
        mockMvc.perform(get("/api/citas/del-dia")
                        .param("fecha", dia.toString())
                        .param("estilistaId", paola.getId().toString())
                        .with(user(LUIS).roles("PERSONAL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].estilistaId").value(luis.getId()))
                .andExpect(jsonPath("$[0].horaInicio").value("10:00:00"));
    }

    @Test
    void elClienteNoPuedeConsultarLaAgendaDelDia() throws Exception {
        mockMvc.perform(get("/api/citas/del-dia")
                        .param("fecha", dia.toString())
                        .with(user("ana@test.com").roles("CLIENTE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void exigeSesionParaConsultarLasCitasDelDia() throws Exception {
        mockMvc.perform(get("/api/citas/del-dia").param("fecha", dia.toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void respondeMuyPorDebajoDelLimiteDeDosSegundos() throws Exception {
        for (int i = 0; i < 10; i++) {
            crearCita(agendaLuis, LocalTime.of(13, 0).plusMinutes(30L * i), EstadoCita.CONFIRMADA);
            crearCita(agendaPaola, LocalTime.of(12, 0).plusMinutes(30L * i), EstadoCita.CONFIRMADA);
        }

        // Calentamiento para que el primer request no pague la inicialización de Jackson y JPA.
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/api/citas/del-dia")
                    .param("fecha", dia.toString())
                    .with(user(ADMIN).roles("ADMIN")));
        }

        int repeticiones = 10;
        long inicio = System.nanoTime();
        for (int i = 0; i < repeticiones; i++) {
            mockMvc.perform(get("/api/citas/del-dia")
                            .param("fecha", dia.toString())
                            .with(user(ADMIN).roles("ADMIN")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(22));
        }
        long promedioMs = (System.nanoTime() - inicio) / 1_000_000 / repeticiones;
        System.out.printf(
                "[rendimiento] GET /api/citas/del-dia: %d ms en promedio sobre %d repeticiones%n",
                promedioMs, repeticiones);

        assertTrue(promedioMs < 2000,
                "Consultar las citas del día tardó " + promedioMs + " ms en promedio (máximo aceptado: 2000 ms).");
    }
}
