package com.erpfinanciero.repositories;

import com.erpfinanciero.model.entities.Usuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Consultas sobre la tabla {@code usuarios}.
 */
@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /**
     * Busca un usuario activo por correo, tanto para iniciar sesión como para registrar la
     * autoría de los cambios.
     */
    Optional<Usuario> findByCorreoAndActivoTrue(String correo);
}
