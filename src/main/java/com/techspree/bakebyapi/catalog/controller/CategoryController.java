package com.techspree.bakebyapi.catalog.controller;

import com.techspree.bakebyapi.catalog.dto.CategoryResponse;
import com.techspree.bakebyapi.catalog.service.CategoryService;
import com.techspree.bakebyapi.common.dto.ApiResponse;
import com.techspree.bakebyapi.common.web.ApiPaths;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public category listing and category details. */
@Slf4j
@RestController
@RequestMapping(ApiPaths.V1 + "/categories")
@RequiredArgsConstructor
public class CategoryController {

  private final CategoryService categoryService;

  @GetMapping
  public ApiResponse<List<CategoryResponse>> listCategories() {
    return ApiResponse.of(categoryService.listCategories());
  }

  @GetMapping("/{categoryId}")
  public ApiResponse<CategoryResponse> getCategory(@PathVariable UUID categoryId) {
    return ApiResponse.of(categoryService.getCategory(categoryId));
  }
}
