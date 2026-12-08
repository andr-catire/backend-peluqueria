package peluqueria.produccion;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Registro histórico e inmutable de un servicio realizado. Se genera cuando el administrador
 * verifica una cita como realizada, congelando el precio y la fecha/hora original de la cita.
 */
@Entity
@Table(
        name = "produccion",
        indexes = {
                @Index(name = "ix_produccion_fecha_realizacion", columnList = "fecha_realizacion"),
                @Index(name = "ix_produccion_servicio", columnList = "servicio_id")
        })
public class Produccion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cita_id", unique = true)
    private Long citaId;

    @Column(name = "servicio_id")
    private Long servicioId;

    @NotBlank
    @Column(name = "servicio_nombre", nullable = false, length = 120)
    private String servicioNombre;

    @NotNull
    @Column(name = "precio_final", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioFinal;

    @NotNull
    @Column(name = "fecha_realizacion", nullable = false)
    private LocalDateTime fechaRealizacion;

    @Column(name = "registrado_en", nullable = false, updatable = false)
    private Instant registradoEn;

    @PrePersist
    void asignarRegistradoEn() {
        if (registradoEn == null) {
            registradoEn = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCitaId() { return citaId; }
    public void setCitaId(Long citaId) { this.citaId = citaId; }

    public Long getServicioId() { return servicioId; }
    public void setServicioId(Long servicioId) { this.servicioId = servicioId; }

    public String getServicioNombre() { return servicioNombre; }
    public void setServicioNombre(String servicioNombre) { this.servicioNombre = servicioNombre; }

    public BigDecimal getPrecioFinal() { return precioFinal; }
    public void setPrecioFinal(BigDecimal precioFinal) { this.precioFinal = precioFinal; }

    public LocalDateTime getFechaRealizacion() { return fechaRealizacion; }
    public void setFechaRealizacion(LocalDateTime fechaRealizacion) { this.fechaRealizacion = fechaRealizacion; }

    public Instant getRegistradoEn() { return registradoEn; }
    public void setRegistradoEn(Instant registradoEn) { this.registradoEn = registradoEn; }
}
