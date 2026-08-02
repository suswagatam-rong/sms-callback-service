package com.tcs.sms.callbackservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MissingServletRequestParameterException;

import javax.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String INVALID_REQUEST_PARAMETERS = "Invalid request parameters";

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            BindException.class,
            ConstraintViolationException.class,
            IllegalArgumentException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<String> handleValidationException(Exception ex) {
        String message = extractValidationMessage(ex);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(message);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleGenericException(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Internal server error");
    }

    private String extractValidationMessage(Exception ex) {
        if (ex instanceof MethodArgumentNotValidException) {
            MethodArgumentNotValidException validationException = (MethodArgumentNotValidException) ex;
            if (validationException.getBindingResult().getFieldError() != null) {
                return validationException.getBindingResult().getFieldError().getDefaultMessage();
            }
            return INVALID_REQUEST_PARAMETERS;
        }
        if (ex instanceof BindException) {
            BindException bindException = (BindException) ex;
            if (bindException.getBindingResult().getFieldError() != null) {
                return bindException.getBindingResult().getFieldError().getDefaultMessage();
            }
            return INVALID_REQUEST_PARAMETERS;
        }
        if (ex instanceof ConstraintViolationException) {
            ConstraintViolationException violationException = (ConstraintViolationException) ex;
            if (!violationException.getConstraintViolations().isEmpty()) {
                return violationException.getConstraintViolations().iterator().next().getMessage();
            }
        }
        if (ex instanceof MissingServletRequestParameterException) {
            MissingServletRequestParameterException missingParam = (MissingServletRequestParameterException) ex;
            return "Missing mandatory parameter " + missingParam.getParameterName();
        }
        return ex.getMessage() != null ? ex.getMessage() : "Invalid request parameters";
    }
}
