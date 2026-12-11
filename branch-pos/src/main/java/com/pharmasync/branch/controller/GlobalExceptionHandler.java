package com.pharmasync.branch.controller;

import com.pharmasync.branch.service.BranchResourceNotFoundException;
import com.pharmasync.domain.batch.InsufficientSellableStockException;
import com.pharmasync.domain.batch.InvalidBatchStateTransitionException;
import com.pharmasync.domain.sync.MissingPrescriptionException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed for request payload");
        problem.setTitle("Validation Error");
        problem.setType(URI.create("https://pharmasync.local/problems/validation-error"));
        problem.setInstance(URI.create(request.getRequestURI()));

        Map<String, String> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        fe -> fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "Invalid value",
                        (a, b) -> a + "; " + b
                ));
        problem.setProperty("errors", fieldErrors);
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableMessage(HttpMessageNotReadableException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Malformed Request Payload");
        problem.setType(URI.create("https://pharmasync.local/problems/malformed-request"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @ExceptionHandler(MissingPrescriptionException.class)
    public ProblemDetail handleMissingPrescription(MissingPrescriptionException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Prescription Required");
        problem.setType(URI.create("https://pharmasync.local/problems/prescription-required"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @ExceptionHandler(InsufficientSellableStockException.class)
    public ProblemDetail handleInsufficientStock(InsufficientSellableStockException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Insufficient Sellable Stock");
        problem.setType(URI.create("https://pharmasync.local/problems/insufficient-stock"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("requestedQuantity", ex.getRequestedQuantity());
        problem.setProperty("availableQuantity", ex.getAvailableQuantity());
        return problem;
    }

    @ExceptionHandler(BranchResourceNotFoundException.class)
    public ProblemDetail handleNotFound(BranchResourceNotFoundException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Resource Not Found");
        problem.setType(URI.create("https://pharmasync.local/problems/not-found"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @ExceptionHandler({IllegalArgumentException.class, InvalidBatchStateTransitionException.class})
    public ProblemDetail handleBadRequest(RuntimeException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid Request");
        problem.setType(URI.create("https://pharmasync.local/problems/bad-request"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
