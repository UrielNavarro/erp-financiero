package com.erpfinanciero.model.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Persona autorizada para acceder al sistema y autora registrada en la auditoría.
 *
 * <p>No hereda de {@link EntidadBase} porque los campos de auditoría apuntan a un usuario y el
 * primero no tendría autor.</p>
 *
 * <p>El sistema no incluye una pantalla de administración de usuarios: se registran directamente en
 * la base de datos con la contraseña cifrada con BCrypt.</p>
 */
@Entity
@Table(name = "usuarios")
@Getter
@Setter
@NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    /** Correo electrónico; es el nombre de acceso del usuario y no puede repetirse. */
    @Column(nullable = false, unique = true, length = 100)
    private String correo;

    /**
     * Hash BCrypt de la contraseña; nunca texto plano.
     */
    @Column(nullable = false, length = 255)
    private String contrasenia;

    /** Un usuario con {@code activo = false} ya no puede iniciar sesión. */
    @Column(nullable = false)
    private Boolean activo = true;
}
