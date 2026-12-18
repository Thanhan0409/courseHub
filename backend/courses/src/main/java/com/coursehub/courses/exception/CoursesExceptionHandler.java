package com.coursehub.courses.exception;

import com.coursehub.courses.dto.ApiError;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class CoursesExceptionHandler {

    @ExceptionHandler(CourseNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(CourseNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ApiError(404, "COURSE_NOT_FOUND", exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(InvalidCategoryException.class)
    public ResponseEntity<ApiError> handleInvalidCategory(InvalidCategoryException exception) {
        return ResponseEntity.badRequest().body(
                new ApiError(400, "INVALID_CATEGORY", exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(InvalidCourseStateException.class)
    public ResponseEntity<ApiError> handleInvalidState(InvalidCourseStateException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ApiError(409, "INVALID_COURSE_STATE", exception.getMessage(), Map.of()));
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

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return ResponseEntity.badRequest().body(
                new ApiError(400, "INVALID_PARAMETER", "Invalid value for parameter: " + exception.getName(), Map.of()));
    }
}