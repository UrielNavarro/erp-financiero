package com.erpfinanciero.repositories;

import com.erpfinanciero.dtos.proveedor.ProveedorComboBoxDTO;
import com.erpfinanciero.model.entities.Proveedor;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Consultas sobre la tabla {@code proveedores}. Las reglas de negocio residen en {@code ProveedorService}.
 */
@Repository
public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    /** Busca un proveedor por id, ignorando los dados de baja. */
    Optional<Proveedor> findByIdAndActivoTrue(Long id);

    /** Sustenta la unicidad de RFC entre los proveedores activos. */
    boolean existsByRfcAndActivoTrue(String rfc);

    /**
     * Busca proveedores activos por coincidencia parcial en nombre, RFC o razón social, sin
     * distinguir mayúsculas. Un texto nulo devuelve todo el catálogo.
     *
     * @param texto    Texto a buscar, o {@code null}.
     * @param pageable Página y ordenamiento.
     */
    @Query("SELECT p FROM Proveedor p WHERE p.activo = true " +
            "AND (:texto IS NULL OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :texto, '%')) " +
            "OR LOWER(p.rfc) LIKE LOWER(CONCAT('%', :texto, '%')) " +
            "OR LOWER(p.razonSocial) LIKE LOWER(CONCAT('%', :texto, '%')))")
    Page<Proveedor> buscarProveedores(@Param("texto") String texto, Pageable pageable);

    /**
     * Proveedores activos proyectados directamente al DTO, sin cargar las entidades completas.
     */
    @Query("SELECT new com.erpfinanciero.dtos.proveedor.ProveedorComboBoxDTO(p.id, p.nombre, p.rfc) " +
            "FROM Proveedor p WHERE p.activo = true ORDER BY p.nombre ASC, p.id ASC")
    List<ProveedorComboBoxDTO> obtenerProveedoresActivosParaCombo();

    /**
     * Proveedores activos e inactivos con al menos una compra activa, para poder filtrar el
     * historial de proveedores dados de baja.
     */
    @Query("SELECT new com.erpfinanciero.dtos.proveedor.ProveedorComboBoxDTO(p.id, p.nombre, p.rfc) " +
            "FROM Proveedor p WHERE p.activo = true " +
            "OR EXISTS (SELECT 1 FROM Compra c WHERE c.proveedor = p AND c.activo = true) " +
            "ORDER BY p.nombre ASC, p.id ASC")
    List<ProveedorComboBoxDTO> obtenerProveedoresParaFiltroCompras();
}
