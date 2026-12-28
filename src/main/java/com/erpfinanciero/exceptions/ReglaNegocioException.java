package com.erpfinanciero.exceptions;

/**
 * Incumplimiento de una regla de negocio. Al ser una {@code RuntimeException}, provoca el
 * rollback de la transacción activa sin requerir cláusulas {@code throws}.
 */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
