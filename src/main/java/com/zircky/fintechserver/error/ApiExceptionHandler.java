package com.zircky.fintechserver.error;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.jpa.JpaSystemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(ApiException.class)
  ProblemDetail handleApi(ApiException exception) {
    return problem(exception.status(), exception.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ProblemDetail handleValidation(MethodArgumentNotValidException exception) {
    ProblemDetail detail = problem(HttpStatus.BAD_REQUEST, "Request validation failed");
    Map<String, String> errors = new LinkedHashMap<>();
    for (FieldError error : exception.getBindingResult().getFieldErrors()) {
      errors.putIfAbsent(error.getField(), error.getDefaultMessage());
    }
    detail.setProperty("errors", errors);
    return detail;
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ProblemDetail handleConflict(DataIntegrityViolationException exception) {
    return problem(HttpStatus.CONFLICT, "The operation conflicts with existing data");
  }

  @ExceptionHandler({DataAccessResourceFailureException.class, JpaSystemException.class})
  ProblemDetail handleDatabaseUnavailable(Exception exception) {
    log.error("Database access failed", exception);
    return databaseUnavailable();
  }

  @ExceptionHandler(TransactionSystemException.class)
  ProblemDetail handleTransactionFailure(TransactionSystemException exception) {
    log.error("Database transaction failed", exception);
    return databaseUnavailable();
  }

  @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
  ProblemDetail handleMalformedRequest(Exception exception) {
    return problem(HttpStatus.BAD_REQUEST, "Request contains an invalid value");
  }

  @ExceptionHandler(Exception.class)
  ProblemDetail handleUnexpected(Exception exception) {
    log.error("Unexpected request failure", exception);
    return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error");
  }

  private ProblemDetail problem(HttpStatus status, String message) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, message);
    detail.setType(URI.create("https://fintech.local/problems/" + status.value()));
    detail.setTitle(status.getReasonPhrase());
    return detail;
  }

  private ProblemDetail databaseUnavailable() {
    ProblemDetail detail = problem(
        HttpStatus.SERVICE_UNAVAILABLE,
        "Database connection was interrupted. Check whether the operation completed before retrying.");
    detail.setProperty("retryable", false);
    return detail;
  }
}
