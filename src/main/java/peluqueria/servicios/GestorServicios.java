package peluqueria.servicios;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import peluqueria.excepcion.ExcepcionReglaNegocio;
/**
 * Reglas de negocio de los servicios. Lo llama ControladorServicio; usa RepositorioServicio y GestorImagenes.
 */
@Service
public class GestorServicios {

    private final RepositorioServicio repositorioServicio;
    private final GestorImagenes gestorImagenes;

    public GestorServicios(RepositorioServicio repositorioServicio, GestorImagenes gestorImagenes) {
        this.repositorioServicio = repositorioServicio;
        this.gestorImagenes = gestorImagenes;
    }

    /**
     * Crea un servicio activo. Si el nombre pertenece a un servicio inactivo, lo reactiva y
     * responde 201 con ese mismo id; si el servicio ya está activo, lanza DUPLICATE.
     */
    @Transactional
    public ServicioRespuesta crear(SolicitudServicio solicitud) {
        return ServicioRespuesta.desde(guardarServicio(solicitud));
    }

    /** Crea o reactiva el servicio y, si llega una imagen, la guarda en el mismo id. */
    @Transactional
    public ServicioRespuesta crear(SolicitudServicio solicitud, MultipartFile imagen) throws IOException {
        Servicio servicio = guardarServicio(solicitud);

        if (imagen != null && !imagen.isEmpty()) {
            gestorImagenes.guardar(servicio.getId(), imagen);
            servicio.setTieneImagen(true);
            servicio = repositorioServicio.save(servicio);
        }

        return ServicioRespuesta.desde(servicio);
    }

    /** Lista los servicios activos ordenados por nombre. Lo usa el GET público. */
    @Transactional(readOnly = true)
    public List<ServicioRespuesta> listar() {
        return repositorioServicio.findByActivoTrueOrderByNombreAsc().stream()
                .map(ServicioRespuesta::desde)
                .toList();
    }

    /** Devuelve un servicio activo por id. Lo usa el GET público de detalle. */
    @Transactional(readOnly = true)
    public ServicioRespuesta obtener(Long id) {
        Servicio servicio = repositorioServicio.findById(id)
                .filter(Servicio::isActivo)
                .orElseThrow(() -> ExcepcionReglaNegocio.noEncontrado(
                        "NOT_FOUND", "El servicio no existe."));
        return ServicioRespuesta.desde(servicio);
    }

    /** Modifica un servicio sin enviar imagen nueva. Lo llama el PUT con JSON. */
    @Transactional
    public ServicioRespuesta actualizar(Long id, SolicitudServicio solicitud, boolean eliminarImagen) {
        try {
            return actualizar(id, solicitud, null, eliminarImagen);
        } catch (IOException excepcion) {
            throw new IllegalStateException("Error inesperado al modificar el servicio.", excepcion);
        }
    }

    /**
     * Modifica un servicio activo. Si llega una imagen, la reemplaza; si {@code eliminarImagen}
     * es true y no llega imagen nueva, borra la actual; si no, conserva la que había.
     */
    @Transactional
    public ServicioRespuesta actualizar(
            Long id, SolicitudServicio solicitud, MultipartFile imagen, boolean eliminarImagen)
            throws IOException {

        Servicio servicio = repositorioServicio.findById(id)
                .filter(Servicio::isActivo)
                .orElseThrow(() -> ExcepcionReglaNegocio.noEncontrado(
                        "NOT_FOUND", "El servicio no existe."));

        String nombre = normalizarNombre(solicitud.nombre());

        repositorioServicio.findByNombreIgnoreCase(nombre)
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    throw ExcepcionReglaNegocio.conflicto(
                            "DUPLICATE", "Ya existe un servicio con ese nombre.");
                });

        servicio.setNombre(nombre);
        servicio.setDescripcion(normalizarDescripcion(solicitud.descripcion()));
        servicio.setCosto(solicitud.precio());
        servicio.setDuracionMinutos(solicitud.duracionMinutos().intValueExact());

        if (imagen != null && !imagen.isEmpty()) {
            gestorImagenes.guardar(id, imagen);
            servicio.setTieneImagen(true);
        } else if (eliminarImagen) {
            gestorImagenes.eliminar(id);
            servicio.setTieneImagen(false);
        }

        return ServicioRespuesta.desde(repositorioServicio.save(servicio));
    }

    /**
     * Elimina definitivamente un servicio. Se bloquea si tiene citas registradas, porque
     * {@code Cita.servicio} es obligatoria. Si no las tiene, quita la relación con los
     * estilistas, borra su imagen y elimina el registro.
     */
    @Transactional
    public void eliminar(Long id) {
        Servicio servicio = repositorioServicio.findById(id)
                .orElseThrow(() -> ExcepcionReglaNegocio.noEncontrado(
                        "NOT_FOUND", "El servicio no existe."));

        if (repositorioServicio.tieneCitas(id)) {
            throw ExcepcionReglaNegocio.conflicto(
                    "SERVICE_IN_USE",
                    "El servicio tiene citas registradas y no se puede eliminar.");
        }

        repositorioServicio.desvincularDeEstilistas(id);

        if (servicio.isTieneImagen()) {
            gestorImagenes.eliminar(id);
        }

        repositorioServicio.deleteById(id);
    }

    private Servicio guardarServicio(SolicitudServicio solicitud) {
        String nombre = normalizarNombre(solicitud.nombre());
        Optional<Servicio> existente = repositorioServicio.findByNombreIgnoreCase(nombre);

        if (existente.isPresent()) {
            Servicio servicio = existente.get();

            if (servicio.isActivo()) {
                throw ExcepcionReglaNegocio.conflicto(
                        "DUPLICATE", "Ya existe un servicio con ese nombre.");
            }

            servicio.setNombre(nombre);
            servicio.setDescripcion(normalizarDescripcion(solicitud.descripcion()));
            servicio.setCosto(solicitud.precio());
            servicio.setDuracionMinutos(solicitud.duracionMinutos().intValueExact());
            servicio.setActivo(true);

            return repositorioServicio.save(servicio);
        }

        Servicio servicio = new Servicio();
        servicio.setNombre(nombre);
        servicio.setDescripcion(normalizarDescripcion(solicitud.descripcion()));
        servicio.setCosto(solicitud.precio());
        servicio.setDuracionMinutos(solicitud.duracionMinutos().intValueExact());
        servicio.setActivo(true);

        return repositorioServicio.save(servicio);
    }

    private static String normalizarNombre(String nombre) {
        return nombre.trim().replaceAll("\\s+", " ");
    }

    private static String normalizarDescripcion(String descripcion) {
        return descripcion == null || descripcion.isBlank() ? null : descripcion.trim();
    }
}
