package com.techspree.bakebyapi.common.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * The error body for every failed request. Built only by {@link GlobalExceptionHandler}.
 *
 * @param status the HTTP status code
 * @param title the HTTP reason phrase
 * @param detail a safe, generic description of the problem
 * @param code the machine-readable {@link ErrorCode} name
 * @param errors one entry per invalid input; present only for validation errors
 */
public record ErrorDetails(
    int status,
    String title,
    String detail,
    String code,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldError> errors) {

  /**
   * One invalid input.
   *
   * @param field the request parameter or body field name
   * @param message why it was rejected; never echoes the rejected value
   */
  public record FieldError(String field, String message) {}
}
