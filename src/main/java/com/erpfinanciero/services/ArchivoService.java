package com.erpfinanciero.services;

import com.erpfinanciero.exceptions.ReglaNegocioException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Almacenamiento en disco de los adjuntos XML y PDF de las compras. Aísla el acceso al sistema
 * de archivos de la lógica de negocio; la base de datos solo guarda las rutas.
 *
 * <p>Los archivos se ubican en las subcarpetas {@code xml} y {@code pdf} de
 * {@code app.archivos.ruta}.</p>
 */
@Service
public class ArchivoService {

    @Value("${app.archivos.ruta}")
    private String rootLocation;

    /**
     * Crea las carpetas de almacenamiento al arrancar. Si no es posible, la aplicación no inicia,
     * para detectar el problema antes de la primera carga.
     */
    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(Paths.get(rootLocation, "xml"));
            Files.createDirectories(Paths.get(rootLocation, "pdf"));
        } catch (IOException e) {
            throw new IllegalStateException("No se pudieron crear las carpetas de almacenamiento en: " + rootLocation, e);
        }
    }

    /**
     * Valida un adjunto opcional: si se envía, no puede estar vacío y su extensión debe
     * corresponder al tipo.
     *
     * @param archivo    Archivo recibido, o {@code null}.
     * @param subcarpeta Tipo esperado: "xml" o "pdf".
     */
    public void validarArchivo(MultipartFile archivo, String subcarpeta) {
        if (archivo == null) {
            return;
        }
        if (archivo.isEmpty()) {
            throw new ReglaNegocioException("El archivo " + subcarpeta.toUpperCase() + " adjunto está vacío o corrupto.");
        }

        String nombreOriginal = archivo.getOriginalFilename();
        if (nombreOriginal == null || !nombreOriginal.toLowerCase().endsWith("." + subcarpeta.toLowerCase())) {
            throw new ReglaNegocioException("El archivo de la sección " + subcarpeta.toUpperCase()
                    + " debe tener extensión ." + subcarpeta.toLowerCase() + ".");
        }
    }

    /**
     * Guarda el archivo con un nombre aleatorio (UUID) para evitar sobrescrituras y no depender del
     * nombre proporcionado por el cliente.
     *
     * @param archivo    Archivo a guardar.
     * @param subcarpeta Destino: "xml" o "pdf".
     * @return Ruta del archivo, con separadores "/", que se persiste en la base de datos.
     */
    public String guardarArchivo(MultipartFile archivo, String subcarpeta) {
        if (archivo == null) {
            throw new ReglaNegocioException("El archivo adjunto es obligatorio.");
        }
        validarArchivo(archivo, subcarpeta);

        String nombreUnico = UUID.randomUUID() + "." + subcarpeta.toLowerCase();
        Path rutaDestino = Paths.get(rootLocation, subcarpeta, nombreUnico);

        try (InputStream contenido = archivo.getInputStream()) {
            Files.copy(contenido, rutaDestino);
            return rutaDestino.toString().replace("\\", "/");
        } catch (IOException e) {
            throw new ReglaNegocioException("Error de E/S: No se pudo persistir el archivo " + archivo.getOriginalFilename());
        }
    }

    /**
     * Elimina un archivo si existe. Debe llamarse después de confirmar el cambio en base de datos,
     * para no perder archivos de una operación fallida.
     */
    public void eliminarArchivoFisico(String rutaString) {
        if (rutaString == null || rutaString.isBlank()) {
            return;
        }

        try {
            Files.deleteIfExists(Paths.get(rutaString));
        } catch (IOException e) {
            throw new ReglaNegocioException("Error de E/S: Imposible eliminar el archivo en la ruta especificada.");
        }
    }

    /**
     * Carga un archivo como {@link Resource} para su descarga.
     *
     * @param rutaFisica Ruta almacenada en la base de datos.
     * @throws ReglaNegocioException si el archivo no existe o no es legible.
     */
    public Resource cargarComoRecurso(String rutaFisica) {
        try {
            Resource recurso = new UrlResource(Paths.get(rutaFisica).toUri());

            if (recurso.exists() && recurso.isReadable()) {
                return recurso;
            }
            throw new ReglaNegocioException("El archivo físico no existe o es ilegible.");
        } catch (MalformedURLException e) {
            throw new ReglaNegocioException("Error al resolver la ruta física del archivo.");
        }
    }
}
