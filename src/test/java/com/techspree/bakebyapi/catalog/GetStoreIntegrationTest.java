package com.techspree.bakebyapi.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import java.util.UUID;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
class GetStoreIntegrationTest {

  private static final String STORE = "/api/v1/stores/{storeId}";

  private static final String INSERT_STORE =
      "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
          + " VALUES (?, ?, '1 Test Road', 'Faridabad', 'Haryana', '121007', '+91 129 4000 9999',"
          + " ?)";

  private static final String INSERT_OPEN_MONDAY_TO_SATURDAY =
      "INSERT INTO store_operating_hours (store_id, day_of_week, opening_time, closing_time,"
          + " is_closed) SELECT s.id, d, TIME '09:00', TIME '21:00', FALSE FROM stores s,"
          + " generate_series(1, 6) AS d WHERE s.code = ?";

  private static final String INSERT_CLOSED_SUNDAY =
      "INSERT INTO store_operating_hours (store_id, day_of_week, opening_time, closing_time,"
          + " is_closed) SELECT id, 7, NULL, NULL, TRUE FROM stores WHERE code = ?";

  @Autowired private MockMvcTester mvc;

  @Autowired private JdbcTemplate jdbcTemplate;

  private UUID storeId(String code) {
    return jdbcTemplate.queryForObject("SELECT id FROM stores WHERE code = ?", UUID.class, code);
  }

  @Test
  @DisplayName("AC-1: GET /api/v1/stores/{sector-15 id} without Authorization is 200 JSON")
  void publicCallReturnsJson() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result.getMvcResult().getRequest().getHeader(HttpHeaders.AUTHORIZATION)).isNull();
  }

  @Test
  @DisplayName("AC-2: sector-15 returns its nine seeded values and no page key")
  void returnsSeedStoreDetails() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data.id").isEqualTo(id.toString());
    assertThat(result).bodyJson().extractingPath("$.data.name").isEqualTo("Bakeby Sector 15");
    assertThat(result).bodyJson().extractingPath("$.data.code").isEqualTo("sector-15");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.addressLine1")
        .isEqualTo("Shop 12, Sector 15 Market");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.addressLine2")
        .isEqualTo("Near Ajronda Chowk");
    assertThat(result).bodyJson().extractingPath("$.data.city").isEqualTo("Faridabad");
    assertThat(result).bodyJson().extractingPath("$.data.state").isEqualTo("Haryana");
    assertThat(result).bodyJson().extractingPath("$.data.pincode").isEqualTo("121007");
    assertThat(result).bodyJson().extractingPath("$.data.phone").isEqualTo("+91 129 4000 1001");
    assertThat(result).bodyJson().doesNotHavePath("$.page");
  }

  @Test
  @DisplayName("AC-3: data and each openingHours entry have exactly the spec keys")
  void hasExactlyTheSpecKeys() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnlyKeys("data");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnlyKeys(
            "id",
            "name",
            "code",
            "addressLine1",
            "addressLine2",
            "city",
            "state",
            "pincode",
            "phone",
            "openingHours");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours")
        .asArray()
        .hasSize(7)
        .allSatisfy(entry ->
            assertThat(entry)
                .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
                .containsOnlyKeys("dayOfWeek", "closed", "opensAt", "closesAt"));
  }

  @Test
  @DisplayName("AC-4: sector-16 has addressLine2 present and null")
  void absentAddressLine2IsNull() {
    // Arrange
    UUID id = storeId("sector-16");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data.code").isEqualTo("sector-16");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsEntry("addressLine2", null);
  }

  @Test
  @DisplayName("AC-5: the response carries no internal or sensitive fields")
  void responseHasNoInternalOrSensitiveFields() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyText()
        .isNotBlank()
        .doesNotContain(
            "isActive",
            "active",
            "createdAt",
            "updatedAt",
            "deliveryFee",
            "minimumOrderAmount",
            "password",
            "hash",
            "secret");
  }

  @Test
  @DisplayName("AC-6: sector-15 opening hours are MONDAY to SUNDAY, each open 09:00 to 21:00")
  void seedHoursAreMondayToSunday() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].dayOfWeek")
        .asArray()
        .containsExactly(
            "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].closed")
        .asArray()
        .hasSize(7)
        .containsOnly(false);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].opensAt")
        .asArray()
        .hasSize(7)
        .containsOnly("09:00");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].closesAt")
        .asArray()
        .hasSize(7)
        .containsOnly("21:00");
  }

  @Test
  @DisplayName("AC-7: a SUNDAY row with is_closed = TRUE is shown closed with null times")
  void closedRowIsShownClosed() {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test Closed Sunday", "test-closed-sun", true);
    jdbcTemplate.update(INSERT_OPEN_MONDAY_TO_SATURDAY, "test-closed-sun");
    jdbcTemplate.update(INSERT_CLOSED_SUNDAY, "test-closed-sun");
    UUID id = storeId("test-closed-sun");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data.openingHours").asArray().hasSize(7);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[6]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnly(
            entry("dayOfWeek", "SUNDAY"),
            entry("closed", true),
            entry("opensAt", null),
            entry("closesAt", null));
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[0]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnly(
            entry("dayOfWeek", "MONDAY"),
            entry("closed", false),
            entry("opensAt", "09:00"),
            entry("closesAt", "21:00"));
  }

  @Test
  @DisplayName("AC-8: with rows for Monday to Saturday only, SUNDAY is filled in as closed")
  void missingDayIsShownClosed() {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test No Sunday", "test-no-sun", true);
    jdbcTemplate.update(INSERT_OPEN_MONDAY_TO_SATURDAY, "test-no-sun");
    UUID id = storeId("test-no-sun");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].dayOfWeek")
        .asArray()
        .containsExactly(
            "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].closed")
        .asArray()
        .containsExactly(false, false, false, false, false, false, true);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[6]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnly(
            entry("dayOfWeek", "SUNDAY"),
            entry("closed", true),
            entry("opensAt", null),
            entry("closesAt", null));
  }

  @Test
  @DisplayName("AC-9: a store with no opening-hours rows is closed all 7 days with null times")
  void storeWithNoHoursIsClosedAllWeek() {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test No Hours", "test-no-hours", true);
    UUID id = storeId("test-no-hours");

    // Act
    MvcTestResult result = mvc.get().uri(STORE, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].dayOfWeek")
        .asArray()
        .containsExactly(
            "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].closed")
        .asArray()
        .hasSize(7)
        .containsOnly(true);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].opensAt")
        .asArray()
        .hasSize(7)
        .containsOnlyNulls();
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[*].closesAt")
        .asArray()
        .hasSize(7)
        .containsOnlyNulls();
  }

  @Test
  @DisplayName("AC-10: a random UUID is 404 NOT_FOUND with detail \"Store not found\"")
  void unknownIdIs404() {
    // Arrange
    UUID unknown = UUID.randomUUID();

    // Act
    MvcTestResult result = mvc.get().uri(STORE, unknown).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Not Found");
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Store not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(unknown.toString());
  }

  @Test
  @DisplayName("AC-11: an inactive store is 404 with a body identical to the unknown-id body")
  void inactiveStoreIs404LikeUnknown() throws Exception {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Closed", "closed-1", false);
    UUID inactive = storeId("closed-1");
    String unknownBody =
        mvc.get().uri(STORE, UUID.randomUUID()).exchange().getResponse().getContentAsString();

    // Act
    MvcTestResult result = mvc.get().uri(STORE, inactive).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().isStrictlyEqualTo(unknownBody);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Store not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(inactive.toString(), "Bakeby Closed");
  }

  @Test
  @DisplayName("AC-15: GET /api/v1/stores still returns 200 with the 11 active stores")
  void listStillReturnsElevenStores() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().hasSize(11);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(11);
  }
}
