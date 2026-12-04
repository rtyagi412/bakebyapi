package com.techspree.bakebyapi.catalog.controller;

import com.techspree.bakebyapi.catalog.dto.StoreResponse;
import com.techspree.bakebyapi.catalog.service.StoreService;
import com.techspree.bakebyapi.common.dto.ApiResponse;
import com.techspree.bakebyapi.common.validation.SafeText;
import com.techspree.bakebyapi.common.web.ApiPaths;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Null;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public store listing. No class-level {@code @Validated}: Spring MVC validates the parameter
 * constraints itself and raises {@code HandlerMethodValidationException}.
 */
@Slf4j
@RestController
@RequestMapping(ApiPaths.V1 + "/stores")
@RequiredArgsConstructor
public class StoreController {

  private final StoreService storeService;

  @GetMapping
  public ApiResponse<List<StoreResponse>> listStores(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
      @RequestParam(required = false) @Null(message = "sorting is not supported") @SafeText
          String sort) {
    return ApiResponse.ofPage(storeService.listStores(null, page, size));
  }
}
