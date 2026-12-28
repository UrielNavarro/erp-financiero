package com.erpfinanciero.model.entities;

import com.erpfinanciero.model.embeddables.DetalleFinanciero;
import com.erpfinanciero.model.embeddables.DetallePago;
import com.erpfinanciero.model.enums.Estatus;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Compra realizada a un proveedor.
 *
 * <p>Los comprobantes XML y PDF son adjuntos: solo se almacenan sus rutas. Montos y condiciones de
 * pago se modelan como objetos incrustados en la misma tabla.</p>
 *
 * <p>La compra conserva su proveedor aunque este se dé de baja. El nombre se obtiene siempre del
 * catálogo, por lo que un cambio de nombre se refleja en las compras existentes.</p>
 */
@Entity
@Table(name = "compras")
@Getter
@Setter
@NoArgsConstructor
public class Compra extends EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Folio del comprobante. No puede repetirse entre las compras activas de un mismo proveedor. */
    @Column(nullable = false, length = 50)
    private String folio;

    /** RFC del emisor del comprobante, de 12 o 13 caracteres. */
    @Column(name = "rfc_emisor", nullable = false, length = 13)
    private String rfcEmisor;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    /** Ruta del XML adjunto; nula si no existe. */
    @Column(name = "ruta_xml", length = 500)
    private String rutaXml;

    /** Ruta del PDF adjunto; nula si no existe. */
    @Column(name = "ruta_pdf", length = 500)
    private String rutaPdf;

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Estatus estatus;

    @Embedded
    private DetalleFinanciero detalleFinanciero;

    @Embedded
    private DetallePago detallePago;

    /**
     * Relación LAZY; el listado la carga junto con la compra para evitar una consulta adicional por
     * fila.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;
}
