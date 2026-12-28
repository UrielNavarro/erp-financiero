package com.erpfinanciero.model.enums;

/**
 * Forma en que se paga (o se pagará) una compra. Los nombres coinciden con el catálogo
 * {@code Utils.catalogoFormaPago} del frontend, que es quien llena los selectores.
 */
public enum FormaPago {
    EFECTIVO,
    CHEQUE_NOMINATIVO,
    TARJETA_DEBITO,
    TARJETA_CREDITO,
    TRANSFERENCIA,
    POR_DEFINIR,
    OTRO
}
