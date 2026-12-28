package com.erpfinanciero.services;

import com.erpfinanciero.dtos.auth.LoginRequestDTO;
import com.erpfinanciero.dtos.auth.LoginResponseDTO;
import com.erpfinanciero.exceptions.ReglaNegocioException;
import com.erpfinanciero.model.entities.Usuario;
import com.erpfinanciero.repositories.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;

/**
 * Inicio de sesión. La verificación de credenciales se delega en el
 * {@link AuthenticationManager} de Spring Security.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;

    /**
     * Valida las credenciales y abre la sesión.
     *
     * <p>Los datos faltantes o incorrectos producen la misma {@link BadCredentialsException}, para no
     * revelar cuál falló. Como el login es un endpoint propio, el contexto de seguridad debe guardarse
     * explícitamente en la sesión HTTP.</p>
     *
     * @param dto      Correo y contraseña.
     * @param request  Petición actual, a la que se liga la sesión.
     * @param response Respuesta actual.
     * @return Datos públicos del usuario.
     */
    public LoginResponseDTO iniciarSesion(LoginRequestDTO dto, HttpServletRequest request, HttpServletResponse response) {
        boolean faltaCorreo = dto.getCorreo() == null || dto.getCorreo().isBlank();
        boolean faltaContrasenia = dto.getContrasenia() == null || dto.getContrasenia().isBlank();
        if (faltaCorreo || faltaContrasenia) {
            throw new BadCredentialsException("Credenciales incompletas.");
        }

        Authentication autenticacion = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.getCorreo(), dto.getContrasenia()));

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacion);
        SecurityContextHolder.setContext(contexto);
        new HttpSessionSecurityContextRepository().saveContext(contexto, request, response);

        Usuario usuario = usuarioRepository.findByCorreoAndActivoTrue(dto.getCorreo())
                .orElseThrow(() -> new ReglaNegocioException("Discrepancia de seguridad: Usuario no localizado tras autenticación."));

        LoginResponseDTO respuesta = new LoginResponseDTO();
        respuesta.setId(usuario.getId());
        respuesta.setNombre(usuario.getNombre());
        respuesta.setCorreo(usuario.getCorreo());
        return respuesta;
    }
}
