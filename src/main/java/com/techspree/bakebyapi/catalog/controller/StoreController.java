package com.techspree.bakebyapi.catalog.controller;

import com.techspree.bakebyapi.catalog.dto.DeliveryZoneResponse;
import com.techspree.bakebyapi.catalog.dto.OpeningHoursResponse;
import com.techspree.bakebyapi.catalog.dto.StoreDetailResponse;
import com.techspree.bakebyapi.catalog.dto.StoreResponse;
import com.techspree.bakebyapi.catalog.service.StoreService;
import com.techspree.bakebyapi.common.dto.ApiResponse;
import com.techspree.bakebyapi.common.validation.SafeText;
import com.techspree.bakebyapi.common.web.ApiPaths;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public store listing, store details, operating hours and delivery zones. No class-level
 * {@code @Validated}: Spring MVC validates the parameter constraints itself and raises {@code
 * HandlerMethodValidationException}.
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
          String sort,
      @RequestParam(required = false)
          @Pattern(regexp = "^[0-9]{6}$", message = "must be exactly 6 digits")
          String pincode) {
    return ApiResponse.ofPage(storeService.listStores(pincode, page, size));
  }

  @GetMapping("/{storeId}")
  public ApiResponse<StoreDetailResponse> getStore(@PathVariable UUID storeId) {
    return ApiResponse.of(storeService.getStore(storeId));
  }

  @GetMapping("/{storeId}/operating-hours")
  public ApiResponse<List<OpeningHoursResponse>> getOperatingHours(@PathVariable UUID storeId) {
    return ApiResponse.of(storeService.getOperatingHours(storeId));
  }

  @GetMapping("/{storeId}/delivery-zones/{pinCode}")
  public ApiResponse<DeliveryZoneResponse> getDeliveryZone(
      @PathVariable UUID storeId,
      @PathVariable("pinCode") @Pattern(regexp = "^[0-9]{6}$", message = "must be exactly 6 digits")
          String pinCode) {
    return ApiResponse.of(storeService.getDeliveryZone(storeId, pinCode));
  }
}
