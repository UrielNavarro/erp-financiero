package com.erpfinanciero.exceptions;

import com.erpfinanciero.dtos.ErrorResponseDTO;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Convierte las excepciones de la aplicación en respuestas JSON uniformes
 * ({@link ErrorResponseDTO}), sin exponer detalles internos del servidor. El frontend muestra el
 * campo {@code message}.
 *
 * <ul>
 *   <li>400: regla de negocio incumplida, datos inválidos o petición mal formada.</li>
 *   <li>401: credenciales incorrectas.</li>
 *   <li>409: conflicto de concurrencia o de integridad de datos.</li>
 *   <li>413: adjunto mayor al permitido.</li>
 *   <li>404, 405, 415, etc.: se respeta el código que asigna el framework.</li>
 *   <li>500: error inesperado; el detalle queda en el log.</li>
 * </ul>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Reglas de negocio incumplidas. El mensaje está redactado para el usuario y se envía sin cambios.
     */
    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<ErrorResponseDTO> manejarReglaNegocio(ReglaNegocioException ex) {
        return construirRespuesta(HttpStatus.BAD_REQUEST, "Error de Validación de Negocio", ex.getMessage());
    }

    /**
     * Credenciales inválidas. El mensaje genérico evita revelar si el correo existe.
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponseDTO> manejarCredencialesInvalidas(BadCredentialsException ex) {
        return construirRespuesta(HttpStatus.UNAUTHORIZED, "Credenciales Inválidas",
                "El correo o la contraseña son incorrectos.");
    }

    /**
     * Restricciones de integridad rechazadas por la base de datos. Las longitudes se validan antes
     * en los DTO para que los errores de captura respondan 400 y no 409.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponseDTO> manejarIntegridadDatos(DataIntegrityViolationException ex) {
        return construirRespuesta(HttpStatus.CONFLICT, "Conflicto en Base de Datos",
                "La operación no pudo completarse porque viola una restricción de integridad.");
    }

    /**
     * Reúne todos los errores de validación de un DTO en un mensaje para corregirlos en un solo intento.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDTO> manejarErroresDeValidacion(MethodArgumentNotValidException ex) {
        String mensaje = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(" | "));

        return construirRespuesta(HttpStatus.BAD_REQUEST, "Error de Validación de Datos", mensaje);
    }

    /**
     * Edición concurrente detectada por {@code ConcurrenciaUtil} o por el {@code @Version} de
     * Hibernate.
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponseDTO> manejarBloqueoOptimista(ObjectOptimisticLockingFailureException ex) {
        return construirRespuesta(HttpStatus.CONFLICT, "Conflicto de Concurrencia",
                "El registro fue modificado por otro usuario mientras usted lo visualizaba. Por favor, recargue la página.");
    }

    /**
     * Cuerpo ilegible: JSON mal formado, tipo incorrecto o valor de enumeración inexistente.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponseDTO> manejarCuerpoIlegible(HttpMessageNotReadableException ex) {
        return construirRespuesta(HttpStatus.BAD_REQUEST, "Error de Validación de Datos",
                "Los datos enviados no tienen un formato válido. Revise los valores capturados e intente de nuevo.");
    }

    /**
     * Parámetro de URL con un tipo incorrecto.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponseDTO> manejarParametroInvalido(MethodArgumentTypeMismatchException ex) {
        return construirRespuesta(HttpStatus.BAD_REQUEST, "Error de Validación de Datos",
                "Uno de los parámetros de la petición tiene un valor inválido.");
    }

    /**
     * Adjuntos que superan los límites multipart configurados. Se usa {@code valueOf(413)} porque
     * el nombre de la constante ha cambiado entre versiones de Spring.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponseDTO> manejarArchivoDemasiadoGrande(MaxUploadSizeExceededException ex) {
        return construirRespuesta(HttpStatus.valueOf(413), "Archivo Demasiado Grande",
                "Uno de los archivos adjuntos excede el tamaño máximo permitido.");
    }

    /**
     * Manejador de respaldo.
     *
     * <p>Las excepciones que implementan {@link ErrorResponse} conservan su código HTTP y no se
     * registran como fallos del servidor. Cualquier otra se registra en el log y responde 500 con un
     * mensaje genérico.</p>
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDTO> manejarExcepcionNoControlada(Exception ex) {
        if (ex instanceof ErrorResponse errorDelFramework) {
            HttpStatus estado = HttpStatus.valueOf(errorDelFramework.getStatusCode().value());
            log.debug("Solicitud no atendida ({}): {}", estado.value(), ex.getMessage());

            return construirRespuesta(estado, "Solicitud No Atendida",
                    "La solicitud no pudo procesarse (código " + estado.value() + ").");
        }

        log.error("Error interno no controlado", ex);

        return construirRespuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Error Interno del Servidor",
                "Ocurrió un error inesperado. Contacte a soporte técnico.");
    }

    /**
     * Construye la respuesta de error con el formato común.
     */
    private ResponseEntity<ErrorResponseDTO> construirRespuesta(HttpStatus estado, String titulo, String mensaje) {
        ErrorResponseDTO cuerpo = new ErrorResponseDTO(LocalDateTime.now(), estado.value(), titulo, mensaje);
        return new ResponseEntity<>(cuerpo, estado);
    }
}
