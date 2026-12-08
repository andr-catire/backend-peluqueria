package peluqueria.produccion;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints de reportes de producción diaria. Exclusivo para ADMIN. */
@RestController
@RequestMapping("/api/produccion")
public class ControladorProduccion {

    private final GestorProduccion gestorProduccion;

    public ControladorProduccion(GestorProduccion gestorProduccion) {
        this.gestorProduccion = gestorProduccion;
    }

    /** Devuelve el resumen de producción filtrado por HOY, SEMANA, MES o ANIO y fecha opcional. */
    @GetMapping("/resumen")
    @PreAuthorize("hasRole('ADMIN')")
    public ResumenProduccionRespuesta obtenerResumen(
            @RequestParam(defaultValue = "HOY") PeriodoReporte periodo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return gestorProduccion.obtenerResumen(periodo, fecha);
    }
}
