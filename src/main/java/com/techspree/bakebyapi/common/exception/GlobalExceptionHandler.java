package com.techspree.bakebyapi.common.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.StringUtils;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Turns every exception into an {@link ErrorDetails} body. This is the only place that builds one.
 * Messages are generic: rejected values, stack traces and internals are never echoed.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final String VALIDATION_DETAIL = "The request has invalid parameters";

  @ExceptionHandler(HandlerMethodValidationException.class)
  public ResponseEntity<ErrorDetails> handleHandlerMethodValidation(
      HandlerMethodValidationException ex) {
    List<ErrorDetails.FieldError> errors = new ArrayList<>();
    for (ParameterValidationResult result : ex.getParameterValidationResults()) {
      if (result instanceof ParameterErrors parameterErrors) {
        parameterErrors
            .getFieldErrors()
            .forEach(fe ->
                errors.add(new ErrorDetails.FieldError(fe.getField(), fe.getDefaultMessage())));
        continue;
      }
      String name = parameterName(result.getMethodParameter());
      result
          .getResolvableErrors()
          .forEach(
              error -> errors.add(new ErrorDetails.FieldError(name, error.getDefaultMessage())));
    }
    return build(ErrorCode.VALIDATION_FAILED, VALIDATION_DETAIL, errors);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ErrorDetails> handleConstraintViolation(ConstraintViolationException ex) {
    List<ErrorDetails.FieldError> errors = new ArrayList<>();
    for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
      errors.add(
          new ErrorDetails.FieldError(
              lastNodeName(violation.getPropertyPath()), violation.getMessage()));
    }
    return build(ErrorCode.VALIDATION_FAILED, VALIDATION_DETAIL, errors);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorDetails> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex) {
    List<ErrorDetails.FieldError> errors = new ArrayList<>();
    ex.getBindingResult()
        .getFieldErrors()
        .forEach(
            fe -> errors.add(new ErrorDetails.FieldError(fe.getField(), fe.getDefaultMessage())));
    ex.getBindingResult()
        .getGlobalErrors()
        .forEach(ge ->
            errors.add(new ErrorDetails.FieldError(ge.getObjectName(), ge.getDefaultMessage())));
    return build(ErrorCode.VALIDATION_FAILED, VALIDATION_DETAIL, errors);
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ErrorDetails> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
    Class<?> requiredType = ex.getRequiredType();
    String typeName = requiredType == null ? "value" : typeLabel(requiredType);
    return build(
        ErrorCode.VALIDATION_FAILED,
        VALIDATION_DETAIL,
        List.of(new ErrorDetails.FieldError(ex.getName(), "must be a valid " + typeName)));
  }

  @ExceptionHandler(ResourceNotFoundException.class)
  public ResponseEntity<ErrorDetails> handleNotFound(ResourceNotFoundException ex) {
    return build(ex.getErrorCode(), ex.getMessage(), List.of());
  }

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ErrorDetails> handleAuthentication(AuthenticationException ex) {
    return build(ErrorCode.UNAUTHENTICATED, "Authentication is required", List.of());
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ErrorDetails> handleAccessDenied(AccessDeniedException ex) {
    return build(
        ErrorCode.FORBIDDEN, "You do not have permission to access this resource", List.of());
  }

  /** A URL with no handler. The requested path is never logged or echoed. */
  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ErrorDetails> handleNoResource(NoResourceFoundException ex) {
    log.debug("No handler for request");
    return build(ErrorCode.NOT_FOUND, "Resource not found", List.of());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorDetails> handleUnexpected(Exception ex) {
    log.error("Unexpected error: {}", ex.getClass().getName());
    return build(ErrorCode.INTERNAL_ERROR, "An unexpected error occurred", List.of());
  }

  private ResponseEntity<ErrorDetails> build(
      ErrorCode code, String detail, List<ErrorDetails.FieldError> errors) {
    HttpStatus status = code.getStatus();
    ErrorDetails body =
        new ErrorDetails(status.value(), status.getReasonPhrase(), detail, code.name(), errors);
    return ResponseEntity.status(status).body(body);
  }

  /** The name the client used: the request parameter, path variable or header name. */
  private static String parameterName(MethodParameter parameter) {
    RequestParam requestParam = parameter.getParameterAnnotation(RequestParam.class);
    if (requestParam != null && StringUtils.hasText(requestParam.name())) {
      return requestParam.name();
    }
    PathVariable pathVariable = parameter.getParameterAnnotation(PathVariable.class);
    if (pathVariable != null && StringUtils.hasText(pathVariable.name())) {
      return pathVariable.name();
    }
    RequestHeader requestHeader = parameter.getParameterAnnotation(RequestHeader.class);
    if (requestHeader != null && StringUtils.hasText(requestHeader.name())) {
      return requestHeader.name();
    }
    String name = parameter.getParameterName();
    return name != null ? name : "arg" + parameter.getParameterIndex();
  }

  private static String lastNodeName(Path path) {
    String name = null;
    for (Path.Node node : path) {
      name = node.getName();
    }
    return name != null ? name : path.toString();
  }

  private static String typeLabel(Class<?> type) {
    if (type == int.class
        || type == Integer.class
        || type == long.class
        || type == Long.class
        || type == short.class
        || type == Short.class) {
      return "integer";
    }
    if (type == double.class
        || type == Double.class
        || type == float.class
        || type == Float.class) {
      return "number";
    }
    if (type == boolean.class || type == Boolean.class) {
      return "boolean";
    }
    return type.getSimpleName();
  }
}
