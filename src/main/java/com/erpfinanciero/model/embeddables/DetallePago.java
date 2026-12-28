package com.erpfinanciero.model.embeddables;

import com.erpfinanciero.model.enums.FormaPago;
import com.erpfinanciero.model.enums.MetodoPago;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Condiciones y fechas de pago, almacenadas en la tabla {@code compras}.
 *
 * <ul>
 *   <li>{@code fechaLimite} es obligatoria: en PPD la captura el usuario y en PUE coincide con la
 *       fecha de emisión.</li>
 *   <li>{@code fechaPago} solo tiene valor cuando la compra está pagada.</li>
 * </ul>
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class DetallePago {

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_pago", nullable = false, length = 30)
    private MetodoPago metodoPago;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pago", nullable = false, length = 30)
    private FormaPago formaPago;

    @Column(name = "fecha_limite", nullable = false)
    private LocalDate fechaLimite;

    @Column(name = "fecha_pago")
    private LocalDate fechaPago;
}
