package com.erpfinanciero.model.entities;

import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Columnas comunes de las entidades principales del negocio.
 *
 * <ul>
 *   <li><b>Baja lógica:</b> los registros se marcan como inactivos en lugar de borrarse, para
 *       conservar el historial.</li>
 *   <li><b>Concurrencia:</b> {@code version} aumenta con cada cambio y permite detectar ediciones
 *       simultáneas.</li>
 *   <li><b>Auditoría:</b> autor y fecha de creación y de última modificación.</li>
 * </ul>
 *
 * <p>Se usan {@code @Getter} y {@code @Setter} en lugar de {@code @Data}, ya que los
 * {@code toString}, {@code equals} y {@code hashCode} generados podrían cargar relaciones LAZY o
 * dar resultados inconsistentes en entidades JPA.</p>
 */
@MappedSuperclass
@Getter
@Setter
public abstract class EntidadBase {

    /** Indicador de baja lógica: {@code false} conserva la fila pero la excluye de las consultas. */
    @Column(nullable = false)
    private Boolean activo = true;

    /** Versión para bloqueo optimista; Hibernate la incrementa en cada actualización. */
    @Version
    @Column(nullable = false)
    private Integer version;

    /** Autor del registro. No puede modificarse. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creado_por_id", nullable = false, updatable = false)
    private Usuario creadoPor;

    /** Autor de la última modificación; nulo si no se ha editado. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actualizado_por_id")
    private Usuario actualizadoPor;

    /** Fecha y hora de creación; la asigna Hibernate automáticamente. */
    @CreationTimestamp
    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    /** Fecha y hora de la última modificación; la actualiza Hibernate automáticamente. */
    @UpdateTimestamp
    @Column(name = "fecha_actualizacion")
    private LocalDateTime fechaActualizacion;
}
