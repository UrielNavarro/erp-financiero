package com.erpfinanciero.dtos;

import java.time.LocalDateTime;

/**
 * Formato común de las respuestas de error de la API, para que el cliente las procese de manera uniforme.
 */
public record ErrorResponseDTO(
        LocalDateTime timestamp,
        Integer status,
        String error,
        String message
) {}
