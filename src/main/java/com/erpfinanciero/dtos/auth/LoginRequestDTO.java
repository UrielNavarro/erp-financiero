package com.erpfinanciero.dtos.auth;

import lombok.Data;

/**
 * Credenciales de inicio de sesión.
 *
 * <p>No usa anotaciones de validación para que un campo faltante reciba la misma respuesta
 * genérica que unas credenciales incorrectas. {@code AuthService} comprueba los campos vacíos.</p>
 */
@Data
public class LoginRequestDTO {
    private String correo;
    private String contrasenia;
}
