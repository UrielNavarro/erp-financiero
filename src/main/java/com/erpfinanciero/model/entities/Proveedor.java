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
 * Proveedor del catálogo, persona física o moral.
 *
 * <p>Su baja es lógica y no afecta las compras asociadas. Las longitudes de columna coinciden con
 * las validaciones de {@code ProveedorDTO}.</p>
 */
@Entity
@Table(name = "proveedores")
@Getter
@Setter
@NoArgsConstructor
public class Proveedor extends EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Nombre corto o alias con el que se identifica al proveedor en la interfaz. */
    @Column(nullable = false, length = 150)
    private String nombre;

    /** Registro Federal de Contribuyentes: 12 caracteres para personas morales y 13 para físicas. */
    @Column(nullable = false, length = 13)
    private String rfc;

    @Column(name = "razon_social", length = 200)
    private String razonSocial;

    @Column(length = 20)
    private String telefono;

    @Column(length = 100)
    private String correo;
}
