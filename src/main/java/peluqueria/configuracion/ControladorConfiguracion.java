package peluqueria.configuracion;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import peluqueria.horario.GestorHorario;
import peluqueria.horario.PropiedadesHorario;

/**
 * Datos de la peluqueria para las vistas (telefono, horario y moneda).
 * Es publico: el catalogo y la agenda lo consultan antes de iniciar sesion.
 */
@RestController
@RequestMapping("/api/configuracion")
public class ControladorConfiguracion {

    private final GestorHorario gestorHorario;
    private final String nombre;
    private final String telefono;
    private final String moneda;

    public ControladorConfiguracion(
            GestorHorario gestorHorario,
            @Value("${app.peluqueria.nombre:Peluquer\u00eda}") String nombre,
            @Value("${app.telefono-peluqueria:}") String telefono,
            @Value("${app.peluqueria.moneda:Bs.}") String moneda) {
        this.gestorHorario = gestorHorario;
        this.nombre = nombre;
        this.telefono = telefono;
        this.moneda = moneda;
    }

    /** Configuracion vigente del salon. */
    @GetMapping
    public ConfiguracionPeluqueriaRespuesta obtener() {
        PropiedadesHorario horario = gestorHorario.actual();
        return new ConfiguracionPeluqueriaRespuesta(
                nombre,
                telefono,
                describirHorario(horario),
                moneda,
                horario.apertura(),
                horario.cierre());
    }

    private static String describirHorario(PropiedadesHorario horario) {
        return "Lunes a s\u00e1bado, %s a %s".formatted(horario.apertura(), horario.cierre());
    }
}
