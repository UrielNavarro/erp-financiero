package com.erpfinanciero.dtos.proveedor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Datos de un proveedor para alta, edición y consulta.
 *
 * <p>Nombre y RFC son obligatorios; el RFC debe tener 12 o 13 caracteres. Las longitudes máximas
 * coinciden con las columnas de la entidad.</p>
 */
@Data
public class ProveedorDTO {

    private Long id;

    @NotBlank(message = "El Nombre (Alias) es obligatorio.")
    @Size(max = 150, message = "El Nombre no puede exceder los 150 caracteres.")
    private String nombre;

    @NotBlank(message = "El RFC es obligatorio.")
    @Size(min = 12, max = 13, message = "El RFC debe tener entre 12 y 13 caracteres.")
    private String rfc;

    @Size(max = 200, message = "La Razón Social no puede exceder los 200 caracteres.")
    private String razonSocial;

    @Size(max = 20, message = "El Teléfono no puede exceder los 20 caracteres.")
    private String telefono;

    @Size(max = 100, message = "El Correo no puede exceder los 100 caracteres.")
    private String correo;

    /**
     * Versión en pantalla, comparada al editar para detectar cambios concurrentes. Al crear se envía 0.
     */
    @NotNull(message = "La versión del registro es obligatoria para evitar conflictos.")
    private Integer version;
}
