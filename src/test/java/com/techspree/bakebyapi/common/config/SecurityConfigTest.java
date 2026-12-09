package com.techspree.bakebyapi.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.common.exception.GlobalExceptionHandler;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Web slice with no application controllers: {@code controllers} names the advice only, so the
 * slice loads {@link GlobalExceptionHandler} (a {@code @RestControllerAdvice}) and no controller.
 */
@WebMvcTest(controllers = GlobalExceptionHandler.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

  @Autowired private MockMvcTester mvc;

  @Test
  @DisplayName("AC-19: POST /api/v1/stores without a token is 401 ErrorDetails UNAUTHENTICATED")
  void postStoresWithoutTokenIs401ErrorDetails() {
    // Act
    MvcTestResult result =
        mvc.post()
            .uri("/api/v1/stores")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}")
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Unauthorized");
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.detail")
        .isEqualTo("Authentication is required");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
  }

  @Test
  @DisplayName(
      "AC-19: any other route without a token is 401 UNAUTHENTICATED and HTTP Basic is off")
  void otherRouteWithoutTokenIs401() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/anything").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).doesNotContainHeader(HttpHeaders.WWW_AUTHENTICATE);
  }

  @Test
  @DisplayName("AC-19: DELETE /api/v1/stores without a token is 401; only GET is public")
  void deleteStoresWithoutTokenIs401() {
    // Act
    MvcTestResult result = mvc.delete().uri("/api/v1/stores").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("AC-1: GET /api/v1/stores is on the public allow-list and is not rejected with 401")
  void getStoresWithoutTokenIsNotRejectedBySecurity() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores").exchange();

    // Assert
    assertThat(result.getResponse().getStatus())
        .isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
        .isNotEqualTo(HttpStatus.FORBIDDEN.value());
  }

  private static final UUID STORE_ID = UUID.fromString("0193a1b2-0000-7000-8000-000000000002");

  @Test
  @DisplayName("AC-13: DELETE /api/v1/stores/{storeId} without a token is 401 UNAUTHENTICATED")
  void deleteStoreByIdWithoutTokenIs401() {
    // Act
    MvcTestResult result = mvc.delete().uri("/api/v1/stores/{storeId}", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName(
      "AC-13: GET /api/v1/stores/{storeId}/products without a token is 401 UNAUTHENTICATED")
  void deeperPathUnderStoreIs401() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores/{storeId}/products", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName(
      "C-1: GET /api/v1/stores/{storeId} is on the allow-list (404 from no handler, not 401)")
  void getStoreByIdIsOnAllowList() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores/{storeId}", STORE_ID).exchange();

    // Assert
    assertThat(result.getResponse().getStatus())
        .isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
        .isNotEqualTo(HttpStatus.FORBIDDEN.value());
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
  }

  @ParameterizedTest(name = "[{index}] {0} on operating-hours without a token is 401")
  @ValueSource(strings = {"POST", "PUT", "DELETE"})
  @DisplayName("AC-9: POST, PUT and DELETE on operating-hours without a token are 401")
  void writeMethodsOnOperatingHoursWithoutTokenAre401(String method) {
    // Act
    MvcTestResult result =
        mvc.method(HttpMethod.valueOf(method))
            .uri("/api/v1/stores/{storeId}/operating-hours", STORE_ID)
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("AC-9: GET /api/v1/stores/{storeId}/operating-hours/x without a token is 401")
  void deeperPathUnderOperatingHoursIs401() {
    // Act
    MvcTestResult result =
        mvc.get().uri("/api/v1/stores/{storeId}/operating-hours/x", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("AC-9: GET /api/v1/stores/{storeId}/products is still 401 after the new entry")
  void storeProductsPathIsStill401() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores/{storeId}/products", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName(
      "AC-9: GET /api/v1/stores/{storeId}/operating-hours is on the allow-list (404 here, not 401)")
  void getOperatingHoursIsOnAllowList() {
    // Act
    MvcTestResult result =
        mvc.get().uri("/api/v1/stores/{storeId}/operating-hours", STORE_ID).exchange();

    // Assert
    assertThat(result.getResponse().getStatus())
        .isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
        .isNotEqualTo(HttpStatus.FORBIDDEN.value());
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
  }

  @ParameterizedTest(name = "[{index}] {0} on a delivery zone without a token is 401")
  @ValueSource(strings = {"POST", "PUT", "DELETE"})
  @DisplayName("AC-10: POST, PUT and DELETE on a delivery zone without a token are 401")
  void writeMethodsOnDeliveryZoneWithoutTokenAre401(String method) {
    // Act
    MvcTestResult result =
        mvc.method(HttpMethod.valueOf(method))
            .uri("/api/v1/stores/{storeId}/delivery-zones/121006", STORE_ID)
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("AC-10: GET /api/v1/stores/{storeId}/delivery-zones (no pincode) is 401")
  void deliveryZonesWithoutPincodeIs401() {
    // Act
    MvcTestResult result =
        mvc.get().uri("/api/v1/stores/{storeId}/delivery-zones", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("AC-10: GET /api/v1/stores/{storeId}/delivery-zones/121006/x is 401")
  void deeperPathUnderDeliveryZoneIs401() {
    // Act
    MvcTestResult result =
        mvc.get().uri("/api/v1/stores/{storeId}/delivery-zones/121006/x", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("C-2: GET /api/v1/stores/{storeId}/delivery-zones/121006 is on the allow-list")
  void getDeliveryZoneIsOnAllowList() {
    // Act
    MvcTestResult result =
        mvc.get().uri("/api/v1/stores/{storeId}/delivery-zones/121006", STORE_ID).exchange();

    // Assert
    assertThat(result.getResponse().getStatus())
        .isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
        .isNotEqualTo(HttpStatus.FORBIDDEN.value());
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
  }

  @ParameterizedTest(name = "[{index}] {0} {1} without a token is 401")
  @CsvSource({
    "POST,/api/v1/categories",
    "PUT,/api/v1/categories",
    "DELETE,/api/v1/categories",
    "POST,/api/v1/categories/0193a1b2-0000-7000-8000-000000000001",
    "PUT,/api/v1/categories/0193a1b2-0000-7000-8000-000000000001",
    "DELETE,/api/v1/categories/0193a1b2-0000-7000-8000-000000000001"
  })
  @DisplayName("AC-10: POST, PUT and DELETE on both category paths without a token are 401")
  void writeMethodsOnCategoriesWithoutTokenAre401(String method, String path) {
    // Act
    MvcTestResult result = mvc.method(HttpMethod.valueOf(method)).uri(path).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("AC-10: GET /api/v1/categories/{categoryId}/x without a token is 401")
  void deeperPathUnderCategoryIs401() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/categories/{categoryId}/x", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @ParameterizedTest(name = "[{index}] GET {0} is on the allow-list")
  @ValueSource(
      strings = {"/api/v1/categories", "/api/v1/categories/0193a1b2-0000-7000-8000-000000000001"})
  @DisplayName("C-1: both category GET routes are on the allow-list (404 here, not 401)")
  void getCategoryRoutesAreOnAllowList(String path) {
    // Act
    MvcTestResult result = mvc.get().uri(path).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
  }

  @Test
  @DisplayName("C-1: GET /api/v1/products is on the allow-list (404 here, not 401)")
  void getProductsIsOnAllowList() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/products").exchange();

    // Assert
    assertThat(result.getResponse().getStatus())
        .isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
        .isNotEqualTo(HttpStatus.FORBIDDEN.value());
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
  }

  @ParameterizedTest(name = "[{index}] {0} {1} without a token is 401")
  @CsvSource({
    "POST,/api/v1/products",
    "PUT,/api/v1/products",
    "DELETE,/api/v1/products",
    "POST,/api/v1/products/0193a1b2-0000-7000-8000-000000000101",
    "PUT,/api/v1/products/0193a1b2-0000-7000-8000-000000000101",
    "DELETE,/api/v1/products/0193a1b2-0000-7000-8000-000000000101"
  })
  @DisplayName("AC-24: POST, PUT and DELETE on both product paths without a token are 401")
  void writeMethodsOnProductsWithoutTokenAre401(String method, String path) {
    // Act
    MvcTestResult result = mvc.method(HttpMethod.valueOf(method)).uri(path).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("AC-24: GET /api/v1/products/{productId}/x without a token is 401")
  void deeperPathUnderProductIs401() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/products/{productId}/x", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }

  @Test
  @DisplayName("C-1: GET /api/v1/products/{productId} is on the allow-list (404 here, not 401)")
  void getProductRoutesAreOnAllowList() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/products/{productId}", STORE_ID).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
  }
}
