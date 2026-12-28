package com.erpfinanciero.dtos.proveedor;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Proveedor reducido para listas desplegables: id, nombre y RFC. El RFC permite buscar por ese
 * dato en el selector.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProveedorComboBoxDTO {
    private Long id;
    private String nombre;
    private String rfc;
}
