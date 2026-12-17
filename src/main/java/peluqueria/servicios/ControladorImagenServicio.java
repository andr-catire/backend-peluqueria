package peluqueria.servicios;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

/** Sirve la imagen pública de un servicio. La usa el catálogo del cliente y del panel. */
@RestController
@RequestMapping("/api/servicios")
public class ControladorImagenServicio {

    private final GestorImagenes gestorImagenes;

    public ControladorImagenServicio(GestorImagenes gestorImagenes) {
        this.gestorImagenes = gestorImagenes;
    }

    @GetMapping("/{idServicio}/imagen")
    public ResponseEntity<byte[]> imagen(@PathVariable Long idServicio, WebRequest peticion) {
        ImagenServicio imagen = gestorImagenes.obtener(idServicio);
        String etag = calcularEtag(imagen.getDatos());

        if (peticion.checkNotModified(etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .cacheControl(CacheControl.noCache().cachePublic())
                    .eTag(etag)
                    .build();
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(imagen.getTipo()))
                .cacheControl(CacheControl.noCache().cachePublic())
                .eTag(etag)
                .body(imagen.getDatos());
    }

    private static String calcularEtag(byte[] datos) {
        try {
            byte[] huella = MessageDigest.getInstance("SHA-256").digest(datos);
            return "\"" + HexFormat.of().formatHex(huella, 0, 16) + "\"";
        } catch (NoSuchAlgorithmException excepcion) {
            throw new IllegalStateException("SHA-256 no disponible.", excepcion);
        }
    }
}
