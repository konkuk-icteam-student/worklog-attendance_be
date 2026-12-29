package com.better.CommuteMate.global.error;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.better.CommuteMate.global.response.Response;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<Response<Map<String, ?>>> respondToDomainException(DomainException exception) {
        ErrorCode code = exception.getErrorCode();
        return ResponseEntity.status(code.getStatus())
                .body(Response.of(false, exception.getMessage(), exception.getDetails()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Response<Map<String, String>>> respondToValidationError(
            MethodArgumentNotValidException exception) {
        Map<String, String> details = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            details.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return ResponseEntity.badRequest()
                .body(Response.of(false, GlobalErrorCode.INVALID_REQUEST.getMessage(), details));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Response<Void>> respondToInvalidRequest(Exception exception) {
        return ResponseEntity.badRequest()
                .body(Response.of(false, GlobalErrorCode.INVALID_REQUEST.getMessage(), null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Response<Void>> respondToUnexpectedError(Exception exception) {
        if (exception instanceof AccessDeniedException accessDeniedException) {
            throw accessDeniedException;
        }
        if (exception instanceof ErrorResponse errorResponse) {
            return ResponseEntity.status(errorResponse.getStatusCode())
                    .body(Response.of(false, "요청을 처리할 수 없습니다.", null));
        }
        log.error("Unhandled exception", exception);
        ErrorCode code = GlobalErrorCode.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(code.getStatus()).body(Response.of(false, code.getMessage(), null));
    }
}
