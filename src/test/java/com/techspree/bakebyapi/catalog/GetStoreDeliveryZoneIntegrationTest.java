package com.techspree.bakebyapi.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import java.net.URI;
import java.util.UUID;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class GetStoreDeliveryZoneIntegrationTest {

  private static final String ZONE = "/api/v1/stores/{storeId}/delivery-zones/{pinCode}";

  private static final String INSERT_STORE =
      "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
          + " VALUES (?, ?, '1 Test Road', 'Faridabad', 'Haryana', '121007', '+91 129 4000 9999',"
          + " ?)";

  private static final String INSERT_ZONE =
      "INSERT INTO store_delivery_zones (store_id, pincode, delivery_fee, minimum_order_amount,"
          + " is_active) SELECT id, ?, ?, ?, ? FROM stores WHERE code = ?";

  @Autowired private MockMvcTester mvc;

  @Autowired private JdbcTemplate jdbcTemplate;

  private UUID storeId(String code) {
    return jdbcTemplate.queryForObject("SELECT id FROM stores WHERE code = ?", UUID.class, code);
  }

  private String unknownStoreBody() throws Exception {
    return mvc.get()
        .uri(ZONE, UUID.randomUUID(), "121006")
        .exchange()
        .getResponse()
        .getContentAsString();
  }

  @Test
  @DisplayName("AC-1: GET delivery-zone without Authorization is 200 JSON")
  void publicCallReturnsJson() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, id, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result.getMvcResult().getRequest().getHeader(HttpHeaders.AUTHORIZATION)).isNull();
  }

  @Test
  @DisplayName("AC-2: sector-15 / 121006 returns pincode, fee 40.00 and minimum 499.00")
  void seededZoneReturnsFeeAndMinimum() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, id, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data.pincode").isEqualTo("121006");
    assertThat(result)
        .bodyText()
        .contains("\"deliveryFee\":40.00", "\"minimumOrderAmount\":499.00");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.deliveryFee")
        .asInstanceOf(InstanceOfAssertFactories.DOUBLE)
        .isEqualTo(40.00);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.minimumOrderAmount")
        .asInstanceOf(InstanceOfAssertFactories.DOUBLE)
        .isEqualTo(499.00);
  }

  @Test
  @DisplayName("AC-3: free-delivery zone 121007 returns fee 0.00 and minimum 299.00")
  void freeDeliveryZoneReturnsZeroFee() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, id, "121007").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data.pincode").isEqualTo("121007");
    assertThat(result).bodyText().contains("\"deliveryFee\":0.00", "\"minimumOrderAmount\":299.00");
  }

  @Test
  @DisplayName("AC-4: data is one object with exactly three keys, no page, no internal fields")
  void hasExactlyTheSpecShape() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, id, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnlyKeys("data");
    assertThat(result).bodyJson().doesNotHavePath("$.page");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnlyKeys("pincode", "deliveryFee", "minimumOrderAmount");
    assertThat(result)
        .bodyText()
        .isNotBlank()
        .doesNotContain(
            "\"id\"", "storeId", "isActive", "\"active\"", "createdAt", "updatedAt", "\"store\"");
  }

  @Test
  @DisplayName("AC-5: NUMERIC(10,2) values 39.90 and 0.10 serialise exactly")
  void moneyIsExactDecimal() {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test Zone Money", "test-zone-money", true);
    jdbcTemplate.update(
        INSERT_ZONE,
        "121006",
        new java.math.BigDecimal("39.90"),
        new java.math.BigDecimal("0.10"),
        true,
        "test-zone-money");
    UUID id = storeId("test-zone-money");

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, id, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyText().contains("\"deliveryFee\":39.90", "\"minimumOrderAmount\":0.10");
  }

  @Test
  @DisplayName("AC-6: a random UUID is 404 NOT_FOUND with detail \"Delivery zone not found\"")
  void unknownStoreIs404() {
    // Arrange
    UUID unknown = UUID.randomUUID();

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, unknown, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Not Found");
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Delivery zone not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(unknown.toString(), "121006");
  }

  @Test
  @DisplayName("AC-7: an inactive store with an active zone is 404, body identical to AC-6")
  void inactiveStoreIs404LikeUnknown() throws Exception {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test Zone Inactive", "test-zone-inactive", false);
    jdbcTemplate.update(
        INSERT_ZONE,
        "121006",
        new java.math.BigDecimal("40.00"),
        new java.math.BigDecimal("499.00"),
        true,
        "test-zone-inactive");
    UUID inactive = storeId("test-zone-inactive");
    String unknownBody = unknownStoreBody();

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, inactive, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().isStrictlyEqualTo(unknownBody);
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Delivery zone not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(inactive.toString(), "Bakeby Test Zone");
  }

  @Test
  @DisplayName("AC-8: sector-15 / 121001 (no zone) is 404, body identical to AC-6")
  void unservedPincodeIs404LikeUnknown() throws Exception {
    // Arrange
    UUID id = storeId("sector-15");
    String unknownBody = unknownStoreBody();

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, id, "121001").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().isStrictlyEqualTo(unknownBody);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Delivery zone not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
  }

  @Test
  @DisplayName("AC-9: an active store with an inactive zone is 404, body identical to AC-6")
  void inactiveZoneIs404LikeUnknown() throws Exception {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test Zone Off", "test-zone-off", true);
    jdbcTemplate.update(
        INSERT_ZONE,
        "121006",
        new java.math.BigDecimal("40.00"),
        new java.math.BigDecimal("499.00"),
        false,
        "test-zone-off");
    UUID id = storeId("test-zone-off");
    String unknownBody = unknownStoreBody();

    // Act
    MvcTestResult result = mvc.get().uri(ZONE, id, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().isStrictlyEqualTo(unknownBody);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Delivery zone not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
  }

  @ParameterizedTest(name = "[{index}] pinCode {0} is rejected")
  @CsvSource({"12100,12100", "1210066,1210066", "12100a,12100a", "%3Cscript%3E,script"})
  @DisplayName("AC-11: a pinCode that is not 6 digits is 400 VALIDATION_FAILED, value not echoed")
  void badPinCodeIs400(String rawPathSegment, String echoFragment) {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result =
        mvc.get()
            .uri(URI.create("/api/v1/stores/" + id + "/delivery-zones/" + rawPathSegment))
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("pinCode");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be exactly 6 digits");
    assertThat(result).bodyText().doesNotContain(echoFragment).doesNotContain("<");
  }

  @ParameterizedTest(name = "[{index}] storeId {0} is rejected")
  @CsvSource({"abc,abc", "123,123", "%3Cscript%3E,script"})
  @DisplayName("AC-12: a storeId that is not a UUID is 400 VALIDATION_FAILED, value not echoed")
  void malformedStoreIdIs400(String rawPathSegment, String echoFragment) {
    // Act
    MvcTestResult result =
        mvc.get()
            .uri(URI.create("/api/v1/stores/" + rawPathSegment + "/delivery-zones/121006"))
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("storeId");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be a valid UUID");
    assertThat(result).bodyText().doesNotContain(echoFragment).doesNotContain("<");
  }
}
