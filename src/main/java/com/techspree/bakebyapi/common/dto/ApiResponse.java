package com.techspree.bakebyapi.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Wrapper for every successful response. {@code page} is present only for paged lists. Build it
 * with {@link #of(Object)} or {@link #ofPage(Page)}.
 */
public record ApiResponse<T>(T data, @JsonInclude(JsonInclude.Include.NON_NULL) PageInfo page) {

  public static <T> ApiResponse<T> of(T data) {
    return new ApiResponse<>(data, null);
  }

  public static <E> ApiResponse<List<E>> ofPage(Page<E> page) {
    return new ApiResponse<>(
        page.getContent(),
        new PageInfo(
            page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages()));
  }
}
