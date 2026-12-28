package com.erpfinanciero.dtos.auth;

import lombok.Data;

/**
 * Datos públicos del usuario autenticado. No incluye la contraseña ni información interna.
 */
@Data
public class LoginResponseDTO {
    private Long id;
    private String nombre;
    private String correo;
}
