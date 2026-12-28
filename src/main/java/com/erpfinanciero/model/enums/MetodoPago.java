package com.erpfinanciero.model.enums;

/**
 * Método de pago fiscal; determina cómo se obtiene la fecha límite.
 *
 * <ul>
 *   <li>{@code PUE} (pago en una sola exhibición): coincide con la fecha de emisión.</li>
 *   <li>{@code PPD} (pago en parcialidades o diferido): la captura el usuario.</li>
 * </ul>
 */
public enum MetodoPago {
    PUE,
    PPD
}
