package com.techspree.bakebyapi.catalog.controller;

import com.techspree.bakebyapi.catalog.dto.ProductDetailResponse;
import com.techspree.bakebyapi.catalog.dto.ProductQuery;
import com.techspree.bakebyapi.catalog.dto.ProductResponse;
import com.techspree.bakebyapi.catalog.dto.ProductSort;
import com.techspree.bakebyapi.catalog.service.ProductService;
import com.techspree.bakebyapi.common.dto.ApiResponse;
import com.techspree.bakebyapi.common.validation.SafeText;
import com.techspree.bakebyapi.common.validation.SinglePattern;
import com.techspree.bakebyapi.common.web.ApiPaths;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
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
 * Public product listing. No class-level {@code @Validated}: Spring MVC validates the parameter
 * constraints itself and raises {@code HandlerMethodValidationException}.
 */
@Slf4j
@RestController
@RequestMapping(ApiPaths.V1 + "/products")
@RequiredArgsConstructor
public class ProductController {

  private final ProductService productService;

  @GetMapping
  public ApiResponse<List<ProductResponse>> listProducts(
      @RequestParam(required = false) UUID categoryId,
      @RequestParam(required = false) Boolean vegetarian,
      @RequestParam(required = false) @Size(max = 150) @SafeText String search,
      @RequestParam(defaultValue = "0") @Min(0) @Max(21474836) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
      // Typed Object on purpose: a repeated sort parameter then arrives as String[] and
      // @SinglePattern rejects it, where a String parameter would join the values with a comma.
      @RequestParam(name = "sort", defaultValue = "name,asc")
          @SinglePattern(
              regexp = "^(name|price),(asc|desc)$",
              message = "must be name,asc, name,desc, price,asc or price,desc")
          Object sort) {
    ProductQuery query =
        new ProductQuery(
            categoryId, vegetarian, search, ProductSort.fromValue((String) sort), page, size);
    return ApiResponse.ofPage(productService.listProducts(query));
  }

  @GetMapping("/{productId}")
  public ApiResponse<ProductDetailResponse> getProduct(@PathVariable UUID productId) {
    return ApiResponse.of(productService.getProduct(productId));
  }
}
