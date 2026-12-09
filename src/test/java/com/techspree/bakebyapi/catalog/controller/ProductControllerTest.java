package com.techspree.bakebyapi.catalog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.techspree.bakebyapi.catalog.dto.AllergenResponse;
import com.techspree.bakebyapi.catalog.dto.ProductCategoryResponse;
import com.techspree.bakebyapi.catalog.dto.ProductDetailResponse;
import com.techspree.bakebyapi.catalog.dto.ProductQuery;
import com.techspree.bakebyapi.catalog.dto.ProductResponse;
import com.techspree.bakebyapi.catalog.dto.ProductSort;
import com.techspree.bakebyapi.catalog.dto.ProductVariantResponse;
import com.techspree.bakebyapi.catalog.service.ProductService;
import com.techspree.bakebyapi.common.config.SecurityConfig;
import com.techspree.bakebyapi.common.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@WebMvcTest(ProductController.class)
@Import(SecurityConfig.class)
class ProductControllerTest {

  private static final UUID PRODUCT_ID = UUID.fromString("0193a1b2-0000-7000-8000-000000000101");

  private static final UUID CATEGORY_ID = UUID.fromString("0193a1b2-0000-7000-8000-000000000001");

  private static final ProductResponse TRUFFLE =
      new ProductResponse(
          PRODUCT_ID,
          "Chocolate Truffle Cake",
          "chocolate-truffle-cake",
          "Eggless chocolate sponge layered with truffle cream.",
          "101",
          true,
          new ProductCategoryResponse(CATEGORY_ID, "Cakes", "cakes"),
          new BigDecimal("550.00"));

  @Autowired private MockMvcTester mvc;

  @MockitoBean private ProductService productService;

  @Test
  @DisplayName("AC-2: GET /api/v1/products wraps the page in data and page, passing the filters")
  void listProductsPassesQueryAndWrapsPage() {
    // Arrange
    given(productService.listProducts(any(ProductQuery.class)))
        .willReturn(new PageImpl<>(List.of(TRUFFLE), PageRequest.of(2, 3), 7));

    // Act
    MvcTestResult result =
        mvc.get()
            .uri("/api/v1/products")
            .queryParam("categoryId", CATEGORY_ID.toString())
            .queryParam("vegetarian", "true")
            .queryParam("search", "  choc ")
            .queryParam("page", "2")
            .queryParam("size", "3")
            .queryParam("sort", "price,desc")
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result)
        .bodyJson()
        .isStrictlyEqualTo(
            """
            {"data":[{"id":"0193a1b2-0000-7000-8000-000000000101","name":"Chocolate Truffle Cake",
            "slug":"chocolate-truffle-cake",
            "description":"Eggless chocolate sponge layered with truffle cream.","imageUrl":"101",
            "vegetarian":true,
            "category":{"id":"0193a1b2-0000-7000-8000-000000000001","name":"Cakes","slug":"cakes"},
            "fromPrice":550.00}],
            "page":{"number":2,"size":3,"totalElements":7,"totalPages":3}}
            """);
    ArgumentCaptor<ProductQuery> captor = ArgumentCaptor.forClass(ProductQuery.class);
    verify(productService).listProducts(captor.capture());
    ProductQuery query = captor.getValue();
    assertThat(query.categoryId()).isEqualTo(CATEGORY_ID);
    assertThat(query.vegetarian()).isTrue();
    assertThat(query.search()).isEqualTo("  choc ");
    assertThat(query.sort()).isEqualTo(ProductSort.PRICE_DESC);
    assertThat(query.page()).isEqualTo(2);
    assertThat(query.size()).isEqualTo(3);
  }

  @Test
  @DisplayName("AC-2: with no parameters the query is no filters, name,asc, page 0, size 20")
  void listProductsUsesDefaults() {
    // Arrange
    given(productService.listProducts(any(ProductQuery.class)))
        .willReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/products").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertThat(result).bodyJson().extractingPath("$.page.number").isEqualTo(0);
    assertThat(result).bodyJson().extractingPath("$.page.size").isEqualTo(20);
    ArgumentCaptor<ProductQuery> captor = ArgumentCaptor.forClass(ProductQuery.class);
    verify(productService).listProducts(captor.capture());
    ProductQuery query = captor.getValue();
    assertThat(query.categoryId()).isNull();
    assertThat(query.vegetarian()).isNull();
    assertThat(query.search()).isNull();
    assertThat(query.sort()).isEqualTo(ProductSort.NAME_ASC);
    assertThat(query.page()).isZero();
    assertThat(query.size()).isEqualTo(20);
  }

  @ParameterizedTest(name = "[{index}] {0}={1} is 400 on {0}")
  @CsvSource({
    "size,0",
    "size,101",
    "size,abc",
    "page,-1",
    "page,21474837",
    "page,abc",
    "categoryId,abc",
    "vegetarian,maybe",
    "search,<script>",
    "sort,NAME",
    "sort,id;asc"
  })
  @DisplayName("AC-14, AC-15, AC-16: a bad parameter is 400 VALIDATION_FAILED, service not called")
  void badParameterIs400AndServiceNotCalled(String name, String value) {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/products").queryParam(name, value).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray().contains(name);
    verifyNoInteractions(productService);
  }

  @Test
  @DisplayName("AC-15: a repeated sort parameter is 400 on field sort, service not called")
  void repeatedSortIs400AndServiceNotCalled() {
    // Act
    MvcTestResult result =
        mvc.get().uri("/api/v1/products?sort=name,asc&sort=price,asc").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray().contains("sort");
    verifyNoInteractions(productService);
  }

  @Test
  @DisplayName("Spec 3: an unexpected failure on the list is 500 INTERNAL_ERROR with no internals")
  void listProductsUnexpectedFailureIs500() {
    // Arrange
    given(productService.listProducts(any(ProductQuery.class)))
        .willThrow(new IllegalStateException("secret-internal-detail"));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/products").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INTERNAL_ERROR");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.detail")
        .isEqualTo("An unexpected error occurred");
    assertThat(result).bodyText().doesNotContain("secret-internal-detail");
  }

  @Test
  @DisplayName(
      "AC-19: GET /api/v1/products/{id} wraps the detail in data with variants and allergens")
  void getProductReturnsServiceResult() {
    // Arrange
    UUID variantId = UUID.fromString("0193a1b2-0000-7000-8000-000000000201");
    UUID allergenId = UUID.fromString("0193a1b2-0000-7000-8000-000000000301");
    given(productService.getProduct(PRODUCT_ID))
        .willReturn(
            new ProductDetailResponse(
                PRODUCT_ID,
                "Chocolate Truffle Cake",
                "chocolate-truffle-cake",
                "Eggless chocolate sponge layered with truffle cream.",
                "101",
                true,
                new ProductCategoryResponse(CATEGORY_ID, "Cakes", "cakes"),
                new BigDecimal("550.00"),
                List.of(new ProductVariantResponse(variantId, "500 g", new BigDecimal("550.00"))),
                List.of(new AllergenResponse(allergenId, "Milk", "Contains milk."))));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/products/{id}", PRODUCT_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result)
        .bodyJson()
        .isStrictlyEqualTo(
            """
            {"data":{"id":"0193a1b2-0000-7000-8000-000000000101","name":"Chocolate Truffle Cake",
            "slug":"chocolate-truffle-cake",
            "description":"Eggless chocolate sponge layered with truffle cream.","imageUrl":"101",
            "vegetarian":true,
            "category":{"id":"0193a1b2-0000-7000-8000-000000000001","name":"Cakes","slug":"cakes"},
            "fromPrice":550.00,
            "variants":[{"id":"0193a1b2-0000-7000-8000-000000000201","name":"500 g","price":550.00}],
            "allergens":[{"id":"0193a1b2-0000-7000-8000-000000000301","name":"Milk",
            "description":"Contains milk."}]}}
            """);
    verify(productService).getProduct(PRODUCT_ID);
  }

  @Test
  @DisplayName("AC-22: an unknown or hidden product is 404 NOT_FOUND ErrorDetails")
  void getProductNotFoundIsErrorDetails() {
    // Arrange
    given(productService.getProduct(PRODUCT_ID))
        .willThrow(new ResourceNotFoundException("Product", PRODUCT_ID));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/products/{id}", PRODUCT_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Product not found");
  }

  @ParameterizedTest(name = "[{index}] productId {0} is 400")
  @ValueSource(strings = {"abc", "123", "%3Cscript%3E"})
  @DisplayName("AC-23: a non-UUID productId is 400 VALIDATION_FAILED on productId, service unused")
  void getProductBadIdIs400(String value) {
    // Act
    MvcTestResult result =
        mvc.get().uri(java.net.URI.create("/api/v1/products/" + value)).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("productId");
    assertThat(result).bodyText().doesNotContain(value).doesNotContain("<script>");
    verifyNoInteractions(productService);
  }
}
