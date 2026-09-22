package com.tcs.sms.callbackservice.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String INVALID_REQUEST_PARAMETERS = "Invalid request parameters";

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            BindException.class,
            MissingServletRequestParameterException.class,
            IllegalArgumentException.class
    })
    public ResponseEntity<String> handleValidationException(Exception ex) {
        log.warn("Validation error: {}", ex.getMessage());
        String message = extractValidationMessage(ex);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.TEXT_PLAIN)
                .body(message);
    }

    @ExceptionHandler(org.springframework.web.servlet.NoHandlerFoundException.class)
    public ResponseEntity<String> handleNotFound(
            NoHandlerFoundException ex, WebRequest request) {
        log.warn("Not found: {}", request.getDescription(false));
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.TEXT_PLAIN)
                .body("Resource not found");
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<String> handleForbidden(
            org.springframework.security.access.AccessDeniedException ex,
            WebRequest request) {
        log.warn("Access denied: {}", request.getDescription(false));
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .contentType(MediaType.TEXT_PLAIN)
                .body("Access denied");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleGenericException(Exception ex) {
        log.error("Unhandled exception", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.TEXT_PLAIN)
                .body("Internal server error");
    }

    private String extractValidationMessage(Exception ex) {
        if (ex instanceof MethodArgumentNotValidException) {
            MethodArgumentNotValidException ve = (MethodArgumentNotValidException) ex;
            if (ve.getBindingResult().getFieldError() != null) {
                return ve.getBindingResult().getFieldError().getDefaultMessage();
            }
            return INVALID_REQUEST_PARAMETERS;
        }
        if (ex instanceof BindException) {
            BindException be = (BindException) ex;
            if (be.getBindingResult().getFieldError() != null) {
                return be.getBindingResult().getFieldError().getDefaultMessage();
            }
            return INVALID_REQUEST_PARAMETERS;
        }
        if (ex instanceof MissingServletRequestParameterException) {
            MissingServletRequestParameterException mpe =
                    (MissingServletRequestParameterException) ex;
            return "Missing mandatory parameter " + mpe.getParameterName();
        }
        return ex.getMessage() != null ? ex.getMessage() : INVALID_REQUEST_PARAMETERS;
    }
}
