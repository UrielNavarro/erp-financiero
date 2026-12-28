package com.erpfinanciero.controllers;

import com.erpfinanciero.dtos.auth.LoginRequestDTO;
import com.erpfinanciero.dtos.auth.LoginResponseDTO;
import com.erpfinanciero.services.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de acceso, bajo {@code /api/auth}. Son las únicas rutas de la API que no exigen
 * una sesión previa.
 *
 * <pre>
 * POST /api/auth/login    Iniciar sesión
 * POST /api/auth/logout   Cerrar sesión
 * </pre>
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * Inicia sesión con correo y contraseña. Las credenciales incorrectas o incompletas producen
     * un 401 con un mensaje genérico.
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> iniciarSesion(
            @RequestBody LoginRequestDTO dto,
            HttpServletRequest request,
            HttpServletResponse response) {

        LoginResponseDTO usuario = authService.iniciarSesion(dto, request, response);
        return ResponseEntity.ok(usuario);
    }

    /**
     * Invalida la sesión en el servidor y limpia la identidad del usuario. Responde 200 aunque no
     * hubiera una sesión activa.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(HttpServletRequest request, HttpServletResponse response) {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();

        if (autenticacion != null) {
            new SecurityContextLogoutHandler().logout(request, response, autenticacion);
        }

        return ResponseEntity.ok().build();
    }
}
