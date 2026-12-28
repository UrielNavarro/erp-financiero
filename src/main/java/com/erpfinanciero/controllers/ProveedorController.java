package com.erpfinanciero.controllers;

import com.erpfinanciero.dtos.proveedor.FiltroProveedorDTO;
import com.erpfinanciero.dtos.proveedor.ProveedorComboBoxDTO;
import com.erpfinanciero.dtos.proveedor.ProveedorDTO;
import com.erpfinanciero.services.ProveedorService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints del catálogo de Proveedores, bajo {@code /api/proveedores}. La clase valida el
 * cuerpo de la petición y delega las reglas de negocio en {@link ProveedorService}. El
 * {@link Principal} identifica por correo al usuario en sesión para la auditoría.
 *
 * <pre>
 * POST   /api/proveedores                      Alta
 * PUT    /api/proveedores/{id}                 Edición
 * DELETE /api/proveedores/{id}                 Baja lógica
 * GET    /api/proveedores/{id}                 Detalle
 * POST   /api/proveedores/buscar               Listado y búsqueda paginados
 * GET    /api/proveedores/activos-combo        Selector del formulario de compra
 * GET    /api/proveedores/combo-filtro-compras Selector del filtro de compras
 * </pre>
 */
@RestController
@RequestMapping("/api/proveedores")
@RequiredArgsConstructor
public class ProveedorController {

    private final ProveedorService proveedorService;

    /** Da de alta un proveedor. Responde 201 (Created) con el registro guardado. */
    @PostMapping
    public ResponseEntity<ProveedorDTO> crear(@Valid @RequestBody ProveedorDTO dto, Principal principal) {
        ProveedorDTO creado = proveedorService.crearProveedor(dto, principal.getName());
        return new ResponseEntity<>(creado, HttpStatus.CREATED);
    }

    /** Edita un proveedor. Responde 409 si otro usuario lo modificó antes. */
    @PutMapping("/{id}")
    public ResponseEntity<ProveedorDTO> actualizar(@PathVariable Long id, @Valid @RequestBody ProveedorDTO dto, Principal principal) {
        ProveedorDTO actualizado = proveedorService.actualizarProveedor(id, dto, principal.getName());
        return ResponseEntity.ok(actualizado);
    }

    /** Da de baja un proveedor (baja lógica). Responde 204 (sin contenido). */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id, Principal principal) {
        proveedorService.eliminarProveedor(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    /** Devuelve el detalle de un proveedor. */
    @GetMapping("/{id}")
    public ResponseEntity<ProveedorDTO> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(proveedorService.obtenerPorId(id));
    }

    /**
     * Listado paginado del catálogo, ordenado por nombre de forma predeterminada. Usa POST porque
     * el filtro viaja en el cuerpo de la petición.
     */
    @PostMapping("/buscar")
    public ResponseEntity<Page<ProveedorDTO>> buscar(
            @RequestBody FiltroProveedorDTO filtro,
            @PageableDefault(sort = "nombre", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(proveedorService.buscarPaginados(filtro, pageable));
    }

    /**
     * Proveedores activos para el formulario de compra. Devuelve solo id, nombre y RFC para
     * mantener ligera la respuesta.
     */
    @GetMapping("/activos-combo")
    public ResponseEntity<List<ProveedorComboBoxDTO>> obtenerActivosParaCombo() {
        return ResponseEntity.ok(proveedorService.obtenerProveedoresActivosParaCombo());
    }

    /**
     * Proveedores para el filtro de compras: los activos y los inactivos que conservan compras
     * activas.
     */
    @GetMapping("/combo-filtro-compras")
    public ResponseEntity<List<ProveedorComboBoxDTO>> obtenerParaFiltroCompras() {
        return ResponseEntity.ok(proveedorService.obtenerProveedoresParaFiltroCompras());
    }
}
