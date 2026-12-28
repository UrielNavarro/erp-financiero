package com.erpfinanciero.model.embeddables;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Montos de una compra, almacenados en la tabla {@code compras}.
 *
 * <p>Los importes usan {@code DECIMAL(15,2)} y el porcentaje de IVA {@code DECIMAL(5,2)}. El monto
 * de IVA y el total se calculan en el servidor a partir del subtotal.</p>
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class DetalleFinanciero {

    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal;

    /** Si la compra está exenta de IVA, el porcentaje se fuerza a 0. */
    @Column(name = "iva_exento", nullable = false)
    private Boolean ivaExento;

    /** Porcentaje de IVA aplicado: 16, 8 o 0. */
    @Column(name = "porcentaje_iva", nullable = false, precision = 5, scale = 2)
    private BigDecimal porcentajeIva;

    @Column(name = "monto_iva", nullable = false, precision = 15, scale = 2)
    private BigDecimal montoIva;

    @Column(name = "total", nullable = false, precision = 15, scale = 2)
    private BigDecimal total;
}
