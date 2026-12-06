package peluqueria.servicios;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;

/**
 * Endpoints REST de servicios. Recibe la petición, valida y delega en GestorServicios.
 * Crear, modificar y eliminar son exclusivos del rol ADMIN.
 */
@RestController
@RequestMapping("/api/servicios")
public class ControladorServicio {

    private final GestorServicios gestorServicios;

    public ControladorServicio(GestorServicios gestorServicios) {
        this.gestorServicios = gestorServicios;
    }

    /** Crea un servicio sin imagen. Solo ADMIN. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServicioRespuesta> crear(@Valid @RequestBody SolicitudServicio solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(gestorServicios.crear(solicitud));
    }

    /** Crea un servicio con imagen opcional. Solo ADMIN. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServicioRespuesta> crearConImagen(
            @Valid @RequestPart("servicio") SolicitudServicio solicitud,
            @RequestPart(value = "imagen", required = false) MultipartFile imagen) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(gestorServicios.crear(solicitud, imagen));
    }

    /** Modifica un servicio sin imagen nueva. Solo ADMIN. */
    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ServicioRespuesta actualizar(
            @PathVariable Long id,
            @Valid @RequestBody SolicitudServicio solicitud,
            @RequestParam(value = "eliminarImagen", defaultValue = "false") boolean eliminarImagen) {
        return gestorServicios.actualizar(id, solicitud, eliminarImagen);
    }

    /** Modifica un servicio con imagen nueva o pidiendo borrar la actual. Solo ADMIN. */
    @PutMapping(path = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ServicioRespuesta actualizarConImagen(
            @PathVariable Long id,
            @Valid @RequestPart("servicio") SolicitudServicio solicitud,
            @RequestPart(value = "imagen", required = false) MultipartFile imagen,
            @RequestParam(value = "eliminarImagen", defaultValue = "false") boolean eliminarImagen)
            throws IOException {
        return gestorServicios.actualizar(id, solicitud, imagen, eliminarImagen);
    }

    /** Elimina definitivamente un servicio. Solo ADMIN. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        gestorServicios.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    /** Lista los servicios activos. Es público: no lleva @PreAuthorize. */
    @GetMapping
    public List<ServicioRespuesta> listar() {
        return gestorServicios.listar();
    }

    /** Devuelve un servicio activo por id. Es público: no lleva @PreAuthorize. */
    @GetMapping("/{id}")
    public ServicioRespuesta obtener(@PathVariable Long id) {
        return gestorServicios.obtener(id);
    }
}
