package com.coursehub.users.exception;

import com.coursehub.users.dto.ApiError;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class UsersExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(UserNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ApiError(404, "USER_NOT_FOUND", exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(UserBannedException.class)
    public ResponseEntity<ApiError> handleUserBanned(UserBannedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                new ApiError(403, "ACCOUNT_BANNED", exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(AlreadyTeacherException.class)
    public ResponseEntity<ApiError> handleAlreadyTeacher(AlreadyTeacherException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ApiError(409, "ALREADY_A_TEACHER", exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(PaymentNotAvailableException.class)
    public ResponseEntity<ApiError> handlePaymentNotAvailable(PaymentNotAvailableException exception) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(
                new ApiError(501, "PAYMENT_SERVICE_NOT_AVAILABLE", exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(AuthServiceUnavailableException.class)
    public ResponseEntity<ApiError> handleAuthServiceUnavailable(AuthServiceUnavailableException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                new ApiError(503, "AUTH_SERVICE_UNAVAILABLE", exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> fields = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                fields.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return ResponseEntity.badRequest().body(
                new ApiError(400, "VALIDATION_FAILED", "Invalid request data", fields));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleInvalidJson() {
        return ResponseEntity.badRequest().body(
                new ApiError(400, "INVALID_JSON", "Request body must be valid JSON", Map.of()));
    }
}