package com.techspree.bakebyapi.common.exception;

import lombok.Getter;

/** Thrown when a requested resource does not exist. The message never includes the lookup key. */
@Getter
public class ResourceNotFoundException extends RuntimeException {

  private final ErrorCode errorCode = ErrorCode.NOT_FOUND;

  public ResourceNotFoundException(String resource, Object key) {
    super(resource + " not found");
  }
}
