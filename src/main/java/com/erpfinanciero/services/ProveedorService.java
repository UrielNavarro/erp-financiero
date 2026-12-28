package com.erpfinanciero.services;

import com.erpfinanciero.dtos.proveedor.FiltroProveedorDTO;
import com.erpfinanciero.dtos.proveedor.ProveedorComboBoxDTO;
import com.erpfinanciero.dtos.proveedor.ProveedorDTO;
import com.erpfinanciero.exceptions.ReglaNegocioException;
import com.erpfinanciero.model.entities.Proveedor;
import com.erpfinanciero.model.entities.Usuario;
import com.erpfinanciero.repositories.ProveedorRepository;
import com.erpfinanciero.repositories.UsuarioRepository;
import com.erpfinanciero.util.ConcurrenciaUtil;
import com.erpfinanciero.util.PaginacionUtil;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de negocio del catálogo de proveedores: unicidad de RFC, auditoría y control de
 * concurrencia. El formato de los campos se valida previamente en {@code ProveedorDTO}.
 */
@Service
@RequiredArgsConstructor
public class ProveedorService {

    private final ProveedorRepository proveedorRepository;
    private final UsuarioRepository usuarioRepository;

    /**
     * Registra un proveedor. No se permite otro proveedor activo con el mismo RFC.
     *
     * @param dto          Datos capturados.
     * @param emailUsuario Correo del usuario en sesión, registrado como creador.
     * @return El proveedor guardado, con id y versión.
     */
    @Transactional
    public ProveedorDTO crearProveedor(ProveedorDTO dto, String emailUsuario) {
        if (proveedorRepository.existsByRfcAndActivoTrue(dto.getRfc())) {
            throw new ReglaNegocioException("Ya existe un proveedor activo con el RFC proporcionado: " + dto.getRfc());
        }

        Usuario auditor = obtenerAuditor(emailUsuario);

        Proveedor proveedor = new Proveedor();
        mapearDtoAEntidad(dto, proveedor);
        proveedor.setCreadoPor(auditor);

        return mapearEntidadADto(proveedorRepository.save(proveedor));
    }

    /**
     * Actualiza un proveedor, rechazando versiones desactualizadas y RFC pertenecientes a otro
     * proveedor activo.
     *
     * @param id           Identificador del proveedor.
     * @param dto          Datos nuevos y versión consultada por el usuario.
     * @param emailUsuario Correo del usuario en sesión.
     */
    @Transactional
    public ProveedorDTO actualizarProveedor(Long id, ProveedorDTO dto, String emailUsuario) {
        Proveedor proveedor = buscarProveedorActivo(id);

        ConcurrenciaUtil.verificarVersion(proveedor.getVersion(), dto.getVersion(), Proveedor.class, proveedor.getId());

        boolean cambioElRfc = !proveedor.getRfc().equalsIgnoreCase(dto.getRfc());
        if (cambioElRfc && proveedorRepository.existsByRfcAndActivoTrue(dto.getRfc())) {
            throw new ReglaNegocioException("El nuevo RFC ya está registrado en otro proveedor activo.");
        }

        Usuario auditor = obtenerAuditor(emailUsuario);

        mapearDtoAEntidad(dto, proveedor);
        proveedor.setActualizadoPor(auditor);

        return mapearEntidadADto(proveedorRepository.save(proveedor));
    }

    /**
     * Baja lógica de un proveedor. Deja de ofrecerse para nuevas compras, pero su historial se
     * conserva.
     *
     * @param id           Identificador del proveedor.
     * @param emailUsuario Correo del usuario en sesión.
     */
    @Transactional
    public void eliminarProveedor(Long id, String emailUsuario) {
        Proveedor proveedor = buscarProveedorActivo(id);
        Usuario auditor = obtenerAuditor(emailUsuario);

        proveedor.setActivo(false);
        proveedor.setActualizadoPor(auditor);
        proveedorRepository.save(proveedor);
    }

    /** Devuelve el detalle de un proveedor activo. */
    @Transactional(readOnly = true)
    public ProveedorDTO obtenerPorId(Long id) {
        return mapearEntidadADto(buscarProveedorActivo(id));
    }

    /**
     * Listado paginado de proveedores activos. Se añade el {@code id} como desempate para mantener
     * un orden estable entre páginas.
     */
    @Transactional(readOnly = true)
    public Page<ProveedorDTO> buscarPaginados(FiltroProveedorDTO filtro, Pageable pageable) {
        String texto = null;
        if (filtro != null && filtro.getTexto() != null && !filtro.getTexto().isBlank()) {
            texto = filtro.getTexto().trim();
        }

        Pageable paginaEstable = PaginacionUtil.conDesempatePorId(pageable, Sort.Direction.ASC);
        return proveedorRepository.buscarProveedores(texto, paginaEstable).map(this::mapearEntidadADto);
    }

    /**
     * Proveedores activos para el formulario de compra.
     */
    @Transactional(readOnly = true)
    public List<ProveedorComboBoxDTO> obtenerProveedoresActivosParaCombo() {
        return proveedorRepository.obtenerProveedoresActivosParaCombo();
    }

    /**
     * Proveedores activos e inactivos con compras activas, para el filtro de compras.
     */
    @Transactional(readOnly = true)
    public List<ProveedorComboBoxDTO> obtenerProveedoresParaFiltroCompras() {
        return proveedorRepository.obtenerProveedoresParaFiltroCompras();
    }

    // --- MÉTODOS DE APOYO INTERNO --- //

    /** Obtiene un proveedor activo o informa que no existe. */
    private Proveedor buscarProveedorActivo(Long id) {
        return proveedorRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new ReglaNegocioException("El proveedor solicitado no existe o fue eliminado."));
    }

    /** Obtiene al usuario en sesión para la auditoría. */
    private Usuario obtenerAuditor(String emailUsuario) {
        return usuarioRepository.findByCorreoAndActivoTrue(emailUsuario)
                .orElseThrow(() -> new ReglaNegocioException("Usuario auditor no encontrado en el sistema."));
    }

    /** Copia los campos editables; id, versión y auditoría no se modifican. */
    private void mapearDtoAEntidad(ProveedorDTO dto, Proveedor proveedor) {
        proveedor.setNombre(dto.getNombre());
        proveedor.setRfc(dto.getRfc());
        proveedor.setRazonSocial(dto.getRazonSocial());
        proveedor.setTelefono(dto.getTelefono());
        proveedor.setCorreo(dto.getCorreo());
    }

    /** Convierte la entidad al DTO que se envía al frontend. */
    private ProveedorDTO mapearEntidadADto(Proveedor proveedor) {
        ProveedorDTO dto = new ProveedorDTO();
        dto.setId(proveedor.getId());
        dto.setVersion(proveedor.getVersion());
        dto.setNombre(proveedor.getNombre());
        dto.setRfc(proveedor.getRfc());
        dto.setRazonSocial(proveedor.getRazonSocial());
        dto.setTelefono(proveedor.getTelefono());
        dto.setCorreo(proveedor.getCorreo());
        return dto;
    }
}
