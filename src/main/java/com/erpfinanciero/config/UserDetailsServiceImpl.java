package com.erpfinanciero.config;

import com.erpfinanciero.model.entities.Usuario;
import com.erpfinanciero.repositories.UsuarioRepository;
import java.util.Collections;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Adapta la entidad {@link Usuario} al contrato {@link UserDetails} de Spring Security, que es
 * quien compara la contraseña mediante BCrypt.
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UserDetailsServiceImpl(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * Busca un usuario activo por su correo.
     *
     * <p>Si no existe o está inactivo, Spring Security lo traduce a {@code BadCredentialsException},
     * por lo que el cliente recibe un mensaje genérico que no revela qué dato falló.</p>
     *
     * <p>La lista de autoridades está vacía porque el sistema no maneja roles.</p>
     *
     * @param email Correo del usuario, que funciona como nombre de acceso.
     * @throws UsernameNotFoundException si el correo no existe o el usuario está inactivo.
     */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByCorreoAndActivoTrue(email)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado o inactivo con el correo: " + email));

        return new User(
                usuario.getCorreo(),
                usuario.getContrasenia(),
                Collections.emptyList()
        );
    }
}
