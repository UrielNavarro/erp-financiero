package com.erpfinanciero.controllers;

import com.erpfinanciero.dtos.compra.CompraDTO;
import com.erpfinanciero.dtos.compra.FiltroCompraDTO;
import com.erpfinanciero.exceptions.ReglaNegocioException;
import com.erpfinanciero.services.ArchivoService;
import com.erpfinanciero.services.CompraService;
import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints de Compras, bajo {@code /api/compras}. La clase solo traduce HTTP a llamadas al
 * servicio.
 *
 * <p>Alta y edición reciben {@code multipart/form-data}: la parte {@code datos} con el JSON de la
 * compra y, opcionalmente, las partes {@code xml} y {@code pdf}. El {@link Principal} identifica
 * al usuario en sesión para la auditoría.</p>
 *
 * <pre>
 * POST   /api/compras                        Alta
 * PUT    /api/compras/{id}                   Edición
 * DELETE /api/compras/{id}                   Baja lógica
 * GET    /api/compras/{id}                   Detalle
 * POST   /api/compras/buscar                 Listado y filtros paginados
 * GET    /api/compras/{id}/archivos/{tipo}   Descarga de adjunto XML o PDF
 * </pre>
 */
@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final CompraService compraService;
    private final ArchivoService archivoService;

    /**
     * Registra una compra con sus adjuntos opcionales. Responde 201 (Created).
     *
     * @param dto       Datos de la compra, validados con {@code @Valid}.
     * @param xml       Archivo XML (opcional).
     * @param pdf       Archivo PDF (opcional).
     * @param principal Usuario en sesión.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CompraDTO> crear(
            @RequestPart("datos") @Valid CompraDTO dto,
            @RequestPart(value = "xml", required = false) MultipartFile xml,
            @RequestPart(value = "pdf", required = false) MultipartFile pdf,
            Principal principal) {

        CompraDTO creada = compraService.crearCompra(dto, principal.getName(), xml, pdf);
        return new ResponseEntity<>(creada, HttpStatus.CREATED);
    }

    /**
     * Actualiza una compra y reemplaza o elimina sus adjuntos. Responde 409 ante una edición
     * concurrente.
     *
     * <p>Los archivos anteriores se borran aquí, una vez que la transacción del servicio se confirmó.
     * Si el guardado falla, la excepción impide llegar al borrado y los archivos se conservan.</p>
     */
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CompraDTO> actualizar(
            @PathVariable Long id,
            @RequestPart("datos") @Valid CompraDTO dto,
            @RequestPart(value = "xml", required = false) MultipartFile xml,
            @RequestPart(value = "pdf", required = false) MultipartFile pdf,
            Principal principal) {

        CompraService.ResultadoActualizacionDTO resultado =
                compraService.actualizarCompra(id, dto, principal.getName(), xml, pdf);

        if (resultado.rutaXmlVieja() != null) {
            archivoService.eliminarArchivoFisico(resultado.rutaXmlVieja());
        }
        if (resultado.rutaPdfVieja() != null) {
            archivoService.eliminarArchivoFisico(resultado.rutaPdfVieja());
        }

        return ResponseEntity.ok(resultado.dto());
    }

    /** Elimina (baja lógica) una compra. Responde 204 (sin contenido). */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id, Principal principal) {
        compraService.eliminarCompra(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    /** Devuelve el detalle de una compra. */
    @GetMapping("/{id}")
    public ResponseEntity<CompraDTO> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(compraService.obtenerPorId(id));
    }

    /**
     * Listado paginado y filtrado de compras.
     *
     * <p>Por defecto ordena por fecha de emisión descendente; el cliente puede indicar otro criterio
     * con {@code ?sort=detalleFinanciero.total,desc}. Usa POST porque el filtro viaja en el cuerpo.</p>
     */
    @PostMapping("/buscar")
    public ResponseEntity<Page<CompraDTO>> buscar(
            @RequestBody FiltroCompraDTO filtro,
            @PageableDefault(sort = "fechaEmision", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(compraService.buscarPaginadas(filtro, pageable));
    }

    /**
     * Descarga un comprobante adjunto. El archivo se entrega como
     * {@code NombreProveedor_Folio.xml} (o {@code .pdf}) y como descarga, no para visualización.
     *
     * @param id   Identificador de la compra.
     * @param tipo "xml" o "pdf".
     */
    @GetMapping("/{id}/archivos/{tipo}")
    public ResponseEntity<Resource> descargarArchivo(@PathVariable Long id, @PathVariable String tipo) {
        if (!tipo.equalsIgnoreCase("xml") && !tipo.equalsIgnoreCase("pdf")) {
            throw new ReglaNegocioException("Tipo de archivo inválido. Solo se admite 'xml' o 'pdf'.");
        }

        CompraService.ArchivoDescargaDTO infoDescarga = compraService.resolverArchivoDescarga(id, tipo);
        Resource recurso = archivoService.cargarComoRecurso(infoDescarga.rutaFisica());

        MediaType tipoContenido = tipo.equalsIgnoreCase("xml") ? MediaType.APPLICATION_XML : MediaType.APPLICATION_PDF;

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + infoDescarga.nombreSugerido() + "\"")
                .contentType(tipoContenido)
                .body(recurso);
    }
}
