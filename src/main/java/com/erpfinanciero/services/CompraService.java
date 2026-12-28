package com.erpfinanciero.services;

import com.erpfinanciero.dtos.compra.CompraDTO;
import com.erpfinanciero.dtos.compra.FiltroCompraDTO;
import com.erpfinanciero.exceptions.ReglaNegocioException;
import com.erpfinanciero.model.embeddables.DetalleFinanciero;
import com.erpfinanciero.model.embeddables.DetallePago;
import com.erpfinanciero.model.entities.Compra;
import com.erpfinanciero.model.entities.Proveedor;
import com.erpfinanciero.model.entities.Usuario;
import com.erpfinanciero.model.enums.Estatus;
import com.erpfinanciero.model.enums.MetodoPago;
import com.erpfinanciero.repositories.CompraRepository;
import com.erpfinanciero.repositories.ProveedorRepository;
import com.erpfinanciero.repositories.UsuarioRepository;
import com.erpfinanciero.util.ConcurrenciaUtil;
import com.erpfinanciero.util.PaginacionUtil;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Reglas de negocio de las compras.
 *
 * <p>El servidor no confía en los cálculos ni validaciones del cliente: recalcula los montos y
 * vuelve a validar todos los datos.</p>
 *
 * <p>Los archivos se escriben en disco solo después de validar la información, para no dejar
 * archivos huérfanos ante datos inválidos.</p>
 */
@Service
@RequiredArgsConstructor
public class CompraService {

    /** Tasa general de IVA, en porcentaje. */
    private static final BigDecimal TASA_IVA_GENERAL = new BigDecimal("16");

    /** Tasa reducida de IVA, en porcentaje. La tasa 0% se valida aparte con signum(). */
    private static final BigDecimal TASA_IVA_REDUCIDA = new BigDecimal("8");

    /**
     * Importe máximo admitido por las columnas DECIMAL(15,2).
     */
    private static final BigDecimal MONTO_MAXIMO = new BigDecimal("9999999999999.99");

    private final CompraRepository compraRepository;
    private final ProveedorRepository proveedorRepository;
    private final UsuarioRepository usuarioRepository;
    private final ArchivoService archivoService;

    /** Reloj de negocio; determina la fecha considerada como "hoy". */
    private final Clock reloj;

    /**
     * Registra una compra.
     *
     * <ul>
     *   <li>Solo se admiten compras nuevas a proveedores activos.</li>
     *   <li>El folio no puede repetirse entre las compras activas del proveedor.</li>
     *   <li>Las reglas de fechas y montos se aplican en {@link #aplicarDetalleFinancieroYPago}.</li>
     * </ul>
     *
     * @param dto          Datos capturados.
     * @param emailUsuario Correo del usuario en sesión, registrado como creador.
     * @param archivoXml   XML adjunto (opcional).
     * @param archivoPdf   PDF adjunto (opcional).
     * @return La compra guardada, con id y versión.
     */
    @Transactional
    public CompraDTO crearCompra(CompraDTO dto, String emailUsuario, MultipartFile archivoXml, MultipartFile archivoPdf) {
        archivoService.validarArchivo(archivoXml, "xml");
        archivoService.validarArchivo(archivoPdf, "pdf");

        Proveedor proveedor = proveedorRepository.findByIdAndActivoTrue(dto.getProveedorId())
                .orElseThrow(() -> new ReglaNegocioException("El proveedor especificado no existe o está inactivo."));

        if (compraRepository.existsByProveedorAndFolioAndActivoTrue(proveedor, dto.getFolio())) {
            throw new ReglaNegocioException("Folio duplicado: Ya existe una compra activa con este folio para el proveedor seleccionado.");
        }

        Usuario auditor = obtenerAuditor(emailUsuario);

        Compra compra = new Compra();
        mapearDatosBasicos(compra, dto, proveedor);
        aplicarDetalleFinancieroYPago(compra, dto);

        if (hayArchivo(archivoXml)) {
            compra.setRutaXml(archivoService.guardarArchivo(archivoXml, "xml"));
        }
        if (hayArchivo(archivoPdf)) {
            compra.setRutaPdf(archivoService.guardarArchivo(archivoPdf, "pdf"));
        }

        compra.setCreadoPor(auditor);
        return mapearADto(compraRepository.save(compra));
    }

    /**
     * Actualiza una compra.
     *
     * <ul>
     *   <li>Una versión desactualizada produce un conflicto de concurrencia (HTTP 409).</li>
     *   <li>La compra puede conservar un proveedor inactivo, pero al cambiarlo el nuevo debe estar
     *       activo.</li>
     *   <li>Un cambio de folio o proveedor no puede duplicar una compra activa.</li>
     * </ul>
     *
     * <p>Un archivo se sustituye al recibir uno nuevo del mismo tipo, o se retira si se marcó para
     * eliminación. El método devuelve las rutas anteriores para borrarlas solo después de confirmar la
     * transacción.</p>
     */
    @Transactional
    public ResultadoActualizacionDTO actualizarCompra(Long id, CompraDTO dto, String emailUsuario, MultipartFile archivoXml, MultipartFile archivoPdf) {
        archivoService.validarArchivo(archivoXml, "xml");
        archivoService.validarArchivo(archivoPdf, "pdf");

        Compra compra = buscarCompraActiva(id);

        ConcurrenciaUtil.verificarVersion(compra.getVersion(), dto.getVersion(), Compra.class, compra.getId());

        Proveedor proveedor = obtenerProveedorParaEdicion(compra, dto.getProveedorId());

        boolean cambioElFolio = !compra.getFolio().equalsIgnoreCase(dto.getFolio());
        boolean cambioElProveedor = !compra.getProveedor().getId().equals(proveedor.getId());
        if ((cambioElFolio || cambioElProveedor)
                && compraRepository.existsByProveedorAndFolioAndActivoTrue(proveedor, dto.getFolio())) {
            throw new ReglaNegocioException("El nuevo folio ya se encuentra registrado para este proveedor.");
        }

        Usuario auditor = obtenerAuditor(emailUsuario);

        mapearDatosBasicos(compra, dto, proveedor);
        aplicarDetalleFinancieroYPago(compra, dto);

        boolean hayXmlNuevo = hayArchivo(archivoXml);
        boolean hayPdfNuevo = hayArchivo(archivoPdf);
        boolean quitarXml = !hayXmlNuevo && Boolean.TRUE.equals(dto.getEliminarXml());
        boolean quitarPdf = !hayPdfNuevo && Boolean.TRUE.equals(dto.getEliminarPdf());

        String rutaXmlVieja = (hayXmlNuevo || quitarXml) ? compra.getRutaXml() : null;
        String rutaPdfVieja = (hayPdfNuevo || quitarPdf) ? compra.getRutaPdf() : null;

        if (hayXmlNuevo) {
            compra.setRutaXml(archivoService.guardarArchivo(archivoXml, "xml"));
        } else if (quitarXml) {
            compra.setRutaXml(null);
        }

        if (hayPdfNuevo) {
            compra.setRutaPdf(archivoService.guardarArchivo(archivoPdf, "pdf"));
        } else if (quitarPdf) {
            compra.setRutaPdf(null);
        }

        compra.setActualizadoPor(auditor);
        Compra compraGuardada = compraRepository.save(compra);

        return new ResultadoActualizacionDTO(mapearADto(compraGuardada), rutaXmlVieja, rutaPdfVieja);
    }

    /**
     * Baja lógica: la compra se excluye de listados y reportes, pero se conserva para trazabilidad
     * junto con el autor de la baja.
     */
    @Transactional
    public void eliminarCompra(Long id, String emailUsuario) {
        Compra compra = buscarCompraActiva(id);
        Usuario auditor = obtenerAuditor(emailUsuario);

        compra.setActivo(false);
        compra.setActualizadoPor(auditor);
        compraRepository.save(compra);
    }

    /**
     * Devuelve el detalle de una compra, incluido su proveedor aunque esté inactivo.
     */
    @Transactional(readOnly = true)
    public CompraDTO obtenerPorId(Long id) {
        return mapearADto(buscarCompraActiva(id));
    }

    /**
     * Listado paginado y filtrado de compras activas.
     *
     * <p>Se añade el {@code id} como criterio de desempate para que los registros con el mismo valor de
     * orden no se repitan ni se omitan entre páginas.</p>
     */
    @Transactional(readOnly = true)
    public Page<CompraDTO> buscarPaginadas(FiltroCompraDTO filtro, Pageable pageable) {
        String texto = null;
        if (filtro.getTexto() != null && !filtro.getTexto().isBlank()) {
            texto = filtro.getTexto().trim();
        }

        Pageable paginaEstable = PaginacionUtil.conDesempatePorId(pageable, Sort.Direction.DESC);

        return compraRepository.buscarCompras(
                texto, filtro.getEstatus(), filtro.getProveedorId(),
                filtro.getMetodoPago(), filtro.getFormaPago(),
                filtro.getAnio(), filtro.getMes(), paginaEstable
        ).map(this::mapearADto);
    }

    /**
     * Obtiene la ruta del adjunto y su nombre de descarga, {@code NombreProveedor_Folio}. Los
     * caracteres especiales del nombre del proveedor se sustituyen.
     *
     * @param tipoArchivo "xml" o "pdf".
     */
    @Transactional(readOnly = true)
    public ArchivoDescargaDTO resolverArchivoDescarga(Long id, String tipoArchivo) {
        Compra compra = buscarCompraActiva(id);

        String ruta = tipoArchivo.equalsIgnoreCase("xml") ? compra.getRutaXml() : compra.getRutaPdf();
        if (ruta == null || ruta.isBlank()) {
            throw new ReglaNegocioException("La compra no tiene un archivo " + tipoArchivo.toUpperCase() + " adjunto.");
        }

        String nombreProveedor = compra.getProveedor().getNombre().replaceAll("[^a-zA-Z0-9.-]", "_");
        String nombreSugerido = nombreProveedor + "_" + compra.getFolio() + "." + tipoArchivo.toLowerCase();

        return new ArchivoDescargaDTO(ruta, nombreSugerido);
    }

    // --- MÉTODOS DE APOYO INTERNO --- //

    /** Obtiene una compra activa o informa que no existe. */
    private Compra buscarCompraActiva(Long id) {
        return compraRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new ReglaNegocioException("La compra solicitada no existe o fue eliminada."));
    }

    /** Obtiene al usuario en sesión para la auditoría. */
    private Usuario obtenerAuditor(String emailUsuario) {
        return usuarioRepository.findByCorreoAndActivoTrue(emailUsuario)
                .orElseThrow(() -> new ReglaNegocioException("Fallo de auditoría: Usuario no identificado."));
    }

    /** Indica si se recibió un archivo con contenido. */
    private boolean hayArchivo(MultipartFile archivo) {
        return archivo != null && !archivo.isEmpty();
    }

    /**
     * Determina el proveedor al editar. El original puede conservarse aunque esté inactivo, para
     * permitir correcciones históricas; uno distinto debe estar activo.
     */
    private Proveedor obtenerProveedorParaEdicion(Compra compra, Long proveedorIdSolicitado) {
        Proveedor proveedorOriginal = compra.getProveedor();

        if (proveedorOriginal.getId().equals(proveedorIdSolicitado)) {
            return proveedorOriginal;
        }

        return proveedorRepository.findByIdAndActivoTrue(proveedorIdSolicitado)
                .orElseThrow(() -> new ReglaNegocioException("El proveedor especificado no existe o está inactivo."));
    }

    /** Copia los datos generales, sin montos, condiciones de pago ni archivos. */
    private void mapearDatosBasicos(Compra compra, CompraDTO dto, Proveedor proveedor) {
        compra.setFolio(dto.getFolio());
        compra.setRfcEmisor(dto.getRfcEmisor());
        compra.setFechaEmision(dto.getFechaEmision());
        compra.setObservaciones(dto.getObservaciones());
        compra.setEstatus(dto.getEstatus());
        compra.setProveedor(proveedor);
    }

    /**
     * Valida y asigna condiciones de pago y montos. El orden de evaluación (fecha límite, montos y
     * fecha de pago) define qué error se informa primero.
     */
    private void aplicarDetalleFinancieroYPago(Compra compra, CompraDTO dto) {
        LocalDate fechaLimite = resolverFechaLimite(dto);
        DetalleFinanciero financiero = calcularDetalleFinanciero(dto.getDetalleFinanciero());
        LocalDate fechaPago = resolverFechaPago(dto);

        DetallePago pago = new DetallePago();
        pago.setMetodoPago(dto.getDetallePago().getMetodoPago());
        pago.setFormaPago(dto.getDetallePago().getFormaPago());
        pago.setFechaLimite(fechaLimite);
        pago.setFechaPago(fechaPago);

        compra.setDetalleFinanciero(financiero);
        compra.setDetallePago(pago);
    }

    /**
     * Determina la fecha límite. En PUE (contado) es la fecha de emisión; en PPD (crédito) es
     * obligatoria y no puede ser anterior a la emisión.
     */
    private LocalDate resolverFechaLimite(CompraDTO dto) {
        if (dto.getDetallePago().getMetodoPago() == MetodoPago.PUE) {
            return dto.getFechaEmision();
        }

        LocalDate fechaLimite = dto.getDetallePago().getFechaLimite();
        if (fechaLimite == null) {
            throw new ReglaNegocioException("El método de pago PPD requiere estrictamente una fecha límite.");
        }
        if (fechaLimite.isBefore(dto.getFechaEmision())) {
            throw new ReglaNegocioException("La Fecha Límite no puede ser anterior a la Fecha de Emisión.");
        }
        return fechaLimite;
    }

    /**
     * Determina la fecha de pago. Solo existe para compras pagadas, donde es obligatoria y debe
     * estar entre la fecha de emisión y la fecha actual del negocio.
     */
    private LocalDate resolverFechaPago(CompraDTO dto) {
        if (dto.getEstatus() != Estatus.PAGADA) {
            return null;
        }

        LocalDate fechaPago = dto.getDetallePago().getFechaPago();
        if (fechaPago == null) {
            throw new ReglaNegocioException("Una compra Pagada exige registrar la Fecha de Pago en la que se liquidó.");
        }
        if (fechaPago.isBefore(dto.getFechaEmision())) {
            throw new ReglaNegocioException("La Fecha de Pago no puede ser anterior a la Fecha de Emisión.");
        }
        if (fechaPago.isAfter(LocalDate.now(reloj))) {
            throw new ReglaNegocioException("La Fecha de Pago no puede ser posterior a la fecha actual.");
        }
        return fechaPago;
    }

    /**
     * Calcula IVA y total con {@link BigDecimal} y redondeo a 2 decimales, para evitar errores de
     * punto flotante.
     *
     * <p>Además del subtotal, se valida que el total no exceda la capacidad de la columna, ya que con
     * IVA puede superar el límite aunque el subtotal sea válido.</p>
     */
    private DetalleFinanciero calcularDetalleFinanciero(CompraDTO.DetalleFinancieroDTO dto) {
        BigDecimal subtotal = dto.getSubtotal().setScale(2, RoundingMode.HALF_UP);
        BigDecimal porcentajeIva = resolverPorcentajeIva(dto.getPorcentajeIva(), dto.getIvaExento());

        BigDecimal montoIva = subtotal.multiply(porcentajeIva)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(montoIva);

        if (total.compareTo(MONTO_MAXIMO) > 0) {
            throw new ReglaNegocioException("El Total (Subtotal más IVA) excede el máximo permitido de 13 enteros y 2 decimales. Reduzca el Subtotal.");
        }

        DetalleFinanciero financiero = new DetalleFinanciero();
        financiero.setSubtotal(subtotal);
        financiero.setIvaExento(dto.getIvaExento());
        financiero.setPorcentajeIva(porcentajeIva);
        financiero.setMontoIva(montoIva);
        financiero.setTotal(total);
        return financiero;
    }

    /**
     * Devuelve 0 si la compra está exenta; en caso contrario solo admite 16%, 8% o 0%.
     */
    private BigDecimal resolverPorcentajeIva(BigDecimal porcentajeSolicitado, Boolean ivaExento) {
        if (Boolean.TRUE.equals(ivaExento)) {
            return BigDecimal.ZERO;
        }

        boolean tasaValida = porcentajeSolicitado.compareTo(TASA_IVA_GENERAL) == 0
                || porcentajeSolicitado.compareTo(TASA_IVA_REDUCIDA) == 0
                || porcentajeSolicitado.signum() == 0;

        if (!tasaValida) {
            throw new ReglaNegocioException("Si la compra no es exenta, el porcentaje de IVA debe ser 16%, 8% o 0%.");
        }
        return porcentajeSolicitado;
    }

    /** Convierte la entidad al DTO que se envía al frontend. */
    private CompraDTO mapearADto(Compra compra) {
        CompraDTO dto = new CompraDTO();
        dto.setId(compra.getId());
        dto.setVersion(compra.getVersion());
        dto.setFolio(compra.getFolio());
        dto.setRfcEmisor(compra.getRfcEmisor());
        dto.setFechaEmision(compra.getFechaEmision());
        dto.setRutaXml(compra.getRutaXml());
        dto.setRutaPdf(compra.getRutaPdf());
        dto.setObservaciones(compra.getObservaciones());
        dto.setEstatus(compra.getEstatus());
        dto.setProveedorId(compra.getProveedor().getId());
        dto.setProveedorNombre(compra.getProveedor().getNombre());

        DetalleFinanciero financiero = compra.getDetalleFinanciero();
        CompraDTO.DetalleFinancieroDTO financieroDTO = new CompraDTO.DetalleFinancieroDTO();
        financieroDTO.setSubtotal(financiero.getSubtotal());
        financieroDTO.setIvaExento(financiero.getIvaExento());
        financieroDTO.setPorcentajeIva(financiero.getPorcentajeIva());
        financieroDTO.setMontoIva(financiero.getMontoIva());
        financieroDTO.setTotal(financiero.getTotal());
        dto.setDetalleFinanciero(financieroDTO);

        DetallePago pago = compra.getDetallePago();
        CompraDTO.DetallePagoDTO pagoDTO = new CompraDTO.DetallePagoDTO();
        pagoDTO.setMetodoPago(pago.getMetodoPago());
        pagoDTO.setFormaPago(pago.getFormaPago());
        pagoDTO.setFechaLimite(pago.getFechaLimite());
        pagoDTO.setFechaPago(pago.getFechaPago());
        dto.setDetallePago(pagoDTO);

        return dto;
    }

    /** Ruta física y nombre de descarga de un adjunto. */
    public record ArchivoDescargaDTO(String rutaFisica, String nombreSugerido) {}

    /**
     * Compra actualizada y rutas de los archivos reemplazados o retirados, pendientes de borrar
     * tras el commit.
     */
    public record ResultadoActualizacionDTO(CompraDTO dto, String rutaXmlVieja, String rutaPdfVieja) {}
}
