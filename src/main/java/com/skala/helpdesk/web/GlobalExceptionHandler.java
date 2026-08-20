package com.skala.helpdesk.web;

import java.time.OffsetDateTime;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.skala.helpdesk.advisor.SafetyViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(SafetyViolationException.class)
    ResponseEntity<ApiError> safety(SafetyViolationException exception) {
        return ResponseEntity.badRequest().body(new ApiError(
                exception.getMessage(), exception.traceId(), OffsetDateTime.now()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> badRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(new ApiError(
                exception.getMessage(), null, OffsetDateTime.now()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return ResponseEntity.badRequest().body(new ApiError(message, null, OffsetDateTime.now()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ApiError(
                "요청을 처리하지 못했습니다.", null, OffsetDateTime.now()));
    }

    record ApiError(String message, String traceId, OffsetDateTime timestamp) {
    }
}

