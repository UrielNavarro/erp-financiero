package com.erpfinanciero.model.enums;

/**
 * Estado de una compra.
 *
 * <ul>
 *   <li>{@code PAGADA}: liquidada; requiere fecha de pago.</li>
 *   <li>{@code PENDIENTE}: por pagar; muestra días corrientes y puede estar vencida.</li>
 *   <li>{@code CANCELADA}: se excluye de los importes de los reportes.</li>
 * </ul>
 */
public enum Estatus {
    PAGADA,
    PENDIENTE,
    CANCELADA
}
