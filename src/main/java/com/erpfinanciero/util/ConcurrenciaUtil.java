package com.erpfinanciero.util;

import org.springframework.orm.ObjectOptimisticLockingFailureException;

/**
 * Control de concurrencia optimista.
 *
 * <p>Evita que un usuario sobrescriba cambios guardados por otro después de que abrió el registro:
 * la versión que envía al guardar debe coincidir con la almacenada.</p>
 */
public final class ConcurrenciaUtil {

    private ConcurrenciaUtil() {
        // Clase de utilidades; no se instancia.
    }

    /**
     * Lanza la misma excepción que Hibernate usa para {@code @Version}, de modo que ambas vías
     * responden HTTP 409.
     *
     * @param versionActual   Versión almacenada.
     * @param versionRecibida Versión que el cliente consultó.
     * @param claseEntidad    Tipo de la entidad.
     * @param idEntidad       Identificador del registro.
     */
    public static void verificarVersion(Integer versionActual, Integer versionRecibida, Class<?> claseEntidad, Object idEntidad) {
        if (!versionActual.equals(versionRecibida)) {
            throw new ObjectOptimisticLockingFailureException(claseEntidad, idEntidad);
        }
    }
}
