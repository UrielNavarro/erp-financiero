package com.erpfinanciero.dtos.compra;

import com.erpfinanciero.model.enums.Estatus;
import com.erpfinanciero.model.enums.FormaPago;
import com.erpfinanciero.model.enums.MetodoPago;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

/**
 * Representación de una compra entre cliente y servidor.
 *
 * <p>Las anotaciones validan formato, obligatoriedad y rangos. Las reglas que relacionan varios
 * campos (fechas, IVA, proveedor) se aplican en {@code CompraService}.</p>
 *
 * <p>{@code id}, {@code rutaXml}, {@code rutaPdf}, {@code proveedorNombre}, {@code montoIva} y
 * {@code total} son de salida; el servidor no toma los valores enviados por el cliente.</p>
 */
@Data
public class CompraDTO {

    private Long id;

    @NotBlank(message = "El folio es obligatorio.")
    @Size(max = 50, message = "El folio no puede exceder los 50 caracteres.")
    private String folio;

    @NotBlank(message = "El RFC del emisor es obligatorio.")
    @Size(min = 12, max = 13, message = "El RFC debe tener entre 12 y 13 caracteres.")
    private String rfcEmisor;

    @NotNull(message = "La fecha de emisión es obligatoria.")
    private LocalDate fechaEmision;

    private String rutaXml;
    private String rutaPdf;
    private String observaciones;

    /**
     * Indican que al editar se quitó un archivo existente sin adjuntar un reemplazo; en ese caso
     * se eliminan la referencia y el archivo físico. No aplican al crear.
     */
    private Boolean eliminarPdf;
    private Boolean eliminarXml;

    @NotNull(message = "El estatus de la compra es obligatorio.")
    private Estatus estatus;

    @NotNull(message = "Debe seleccionar un proveedor válido.")
    private Long proveedorId;

    /**
     * Nombre actual del proveedor, solo de salida. Permite mostrarlo aunque el proveedor esté
     * inactivo.
     */
    private String proveedorNombre;

    /**
     * Versión que el usuario tiene en pantalla, usada para detectar ediciones concurrentes. Al crear se envía 0.
     */
    @NotNull(message = "La versión del registro es obligatoria para evitar conflictos.")
    private Integer version;

    @NotNull(message = "Los detalles financieros son obligatorios.")
    @Valid
    private DetalleFinancieroDTO detalleFinanciero;

    @NotNull(message = "Los detalles de pago son obligatorios.")
    @Valid
    private DetallePagoDTO detallePago;

    /**
     * Montos de la compra. El usuario captura subtotal y porcentaje de IVA; el servidor calcula
     * {@code montoIva} y {@code total}.
     */
    @Data
    public static class DetalleFinancieroDTO {

        /**
         * Mayor que 0, con un máximo de 13 enteros y 2 decimales, en correspondencia con la columna
         * {@code DECIMAL(15,2)}.
         */
        @NotNull(message = "El subtotal es obligatorio.")
        @DecimalMin(value = "0.00", inclusive = false, message = "El subtotal debe ser mayor a 0.")
        @Digits(integer = 13, fraction = 2, message = "El subtotal admite máximo 13 enteros y 2 decimales.")
        private BigDecimal subtotal;

        @NotNull(message = "Debe especificar si la compra está exenta de IVA.")
        private Boolean ivaExento;

        @NotNull(message = "El porcentaje de IVA es obligatorio.")
        private BigDecimal porcentajeIva;

        private BigDecimal montoIva;
        private BigDecimal total;
    }

    /**
     * Condiciones y fechas de pago. Las dependencias entre método, estatus y fechas se validan en
     * {@code CompraService}.
     */
    @Data
    public static class DetallePagoDTO {

        @NotNull(message = "El método de pago es obligatorio.")
        private MetodoPago metodoPago;

        @NotNull(message = "La forma de pago es obligatoria.")
        private FormaPago formaPago;

        private LocalDate fechaLimite;
        private LocalDate fechaPago;
    }
}
