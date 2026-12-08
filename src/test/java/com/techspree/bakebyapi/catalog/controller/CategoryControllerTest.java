package com.techspree.bakebyapi.catalog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.techspree.bakebyapi.catalog.dto.CategoryResponse;
import com.techspree.bakebyapi.catalog.service.CategoryService;
import com.techspree.bakebyapi.common.config.SecurityConfig;
import com.techspree.bakebyapi.common.exception.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@WebMvcTest(CategoryController.class)
@Import(SecurityConfig.class)
class CategoryControllerTest {

  private static final UUID CATEGORY_ID = UUID.fromString("0193a1b2-0000-7000-8000-000000000001");

  private static final CategoryResponse CAKES =
      new CategoryResponse(CATEGORY_ID, "Cakes", "cakes", "Celebration and everyday cakes.", "1");

  @Autowired private MockMvcTester mvc;

  @MockitoBean private CategoryService categoryService;

  @Test
  @DisplayName("AC-2: GET /api/v1/categories wraps the service result in data, with no page")
  void listCategoriesReturnsServiceResult() {
    // Arrange
    given(categoryService.listCategories()).willReturn(List.of(CAKES));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/categories").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result)
        .bodyJson()
        .isStrictlyEqualTo(
            """
            {"data":[{"id":"0193a1b2-0000-7000-8000-000000000001","name":"Cakes","slug":"cakes",
            "description":"Celebration and everyday cakes.","imageUrl":"1"}]}
            """);
  }

  @Test
  @DisplayName("AC-6: GET /api/v1/categories/{categoryId} wraps the service result in data")
  void getCategoryReturnsServiceResult() {
    // Arrange
    given(categoryService.getCategory(CATEGORY_ID)).willReturn(CAKES);

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/categories/{id}", CATEGORY_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .isStrictlyEqualTo(
            """
            {"data":{"id":"0193a1b2-0000-7000-8000-000000000001","name":"Cakes","slug":"cakes",
            "description":"Celebration and everyday cakes.","imageUrl":"1"}}
            """);
    verify(categoryService).getCategory(CATEGORY_ID);
  }

  @Test
  @DisplayName("AC-8: a not-found category is 404 ErrorDetails NOT_FOUND")
  void getCategoryNotFoundIsErrorDetails() {
    // Arrange
    given(categoryService.getCategory(CATEGORY_ID))
        .willThrow(new ResourceNotFoundException("Category", CATEGORY_ID));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/categories/{id}", CATEGORY_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Category not found");
    assertThat(result).bodyText().doesNotContain(CATEGORY_ID.toString());
  }

  @Test
  @DisplayName("AC-11: a bad categoryId is 400 and the service is not called")
  void getCategoryBadIdIs400() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/categories/abc").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("categoryId");
    verifyNoInteractions(categoryService);
  }

  @Test
  @DisplayName("Spec 3: an unexpected failure on the list is 500 INTERNAL_ERROR with no internals")
  void listCategoriesUnexpectedFailureIs500() {
    // Arrange
    given(categoryService.listCategories())
        .willThrow(new IllegalStateException("secret-internal-detail"));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/categories").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INTERNAL_ERROR");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.detail")
        .isEqualTo("An unexpected error occurred");
    assertThat(result).bodyText().doesNotContain("secret-internal-detail");
  }
}
