package com.techspree.bakebyapi.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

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
class GetStoreOperatingHoursIntegrationTest {

  private static final String HOURS = "/api/v1/stores/{storeId}/operating-hours";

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
  @DisplayName("AC-1: GET operating-hours without Authorization is 200 JSON")
  void publicCallReturnsJson() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(HOURS, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result.getMvcResult().getRequest().getHeader(HttpHeaders.AUTHORIZATION)).isNull();
  }

  @Test
  @DisplayName("AC-2: sector-15 hours are MONDAY to SUNDAY, each open 09:00 to 21:00")
  void seedHoursAreMondayToSunday() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(HOURS, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].dayOfWeek")
        .asArray()
        .containsExactly(
            "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].closed")
        .asArray()
        .hasSize(7)
        .containsOnly(false);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].opensAt")
        .asArray()
        .hasSize(7)
        .containsOnly("09:00");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].closesAt")
        .asArray()
        .hasSize(7)
        .containsOnly("21:00");
  }

  @Test
  @DisplayName("AC-3: data is an array of exactly the four keys, no page and no store fields")
  void hasExactlyTheSpecShape() {
    // Arrange
    UUID id = storeId("sector-15");

    // Act
    MvcTestResult result = mvc.get().uri(HOURS, id).exchange();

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
        .asArray()
        .hasSize(7)
        .allSatisfy(entry ->
            assertThat(entry)
                .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
                .containsOnlyKeys("dayOfWeek", "closed", "opensAt", "closesAt"));
    assertThat(result)
        .bodyText()
        .isNotBlank()
        .doesNotContain(
            "\"id\"",
            "isActive",
            "active",
            "createdAt",
            "updatedAt",
            "\"name\"",
            "\"phone\"",
            "id",
            "name",
            "phone");
  }

  @Test
  @DisplayName("AC-4: a SUNDAY row with is_closed = TRUE is shown closed with null times")
  void closedRowIsShownClosed() {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test Hours Closed Sunday", "test-closed-sun", true);
    jdbcTemplate.update(INSERT_OPEN_MONDAY_TO_SATURDAY, "test-closed-sun");
    jdbcTemplate.update(INSERT_CLOSED_SUNDAY, "test-closed-sun");
    UUID id = storeId("test-closed-sun");

    // Act
    MvcTestResult result = mvc.get().uri(HOURS, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().hasSize(7);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[6]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnly(
            entry("dayOfWeek", "SUNDAY"),
            entry("closed", true),
            entry("opensAt", null),
            entry("closesAt", null));
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[0]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnly(
            entry("dayOfWeek", "MONDAY"),
            entry("closed", false),
            entry("opensAt", "09:00"),
            entry("closesAt", "21:00"));
  }

  @Test
  @DisplayName("AC-5: with rows for Monday to Saturday only, SUNDAY is filled in as closed")
  void missingDayIsShownClosed() {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test Hours No Sunday", "test-no-sun", true);
    jdbcTemplate.update(INSERT_OPEN_MONDAY_TO_SATURDAY, "test-no-sun");
    UUID id = storeId("test-no-sun");

    // Act
    MvcTestResult result = mvc.get().uri(HOURS, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().hasSize(7);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].closed")
        .asArray()
        .containsExactly(false, false, false, false, false, false, true);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[6]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnly(
            entry("dayOfWeek", "SUNDAY"),
            entry("closed", true),
            entry("opensAt", null),
            entry("closesAt", null));
  }

  @Test
  @DisplayName("AC-6: a store with no hours rows is closed all 7 days with null times")
  void storeWithNoHoursIsClosedAllWeek() {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test Hours None", "test-no-hours", true);
    UUID id = storeId("test-no-hours");

    // Act
    MvcTestResult result = mvc.get().uri(HOURS, id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].dayOfWeek")
        .asArray()
        .containsExactly(
            "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].closed")
        .asArray()
        .hasSize(7)
        .containsOnly(true);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].opensAt")
        .asArray()
        .hasSize(7)
        .containsOnlyNulls();
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].closesAt")
        .asArray()
        .hasSize(7)
        .containsOnlyNulls();
  }

  @Test
  @DisplayName("AC-7: a random UUID is 404 NOT_FOUND with detail \"Store not found\"")
  void unknownIdIs404() {
    // Arrange
    UUID unknown = UUID.randomUUID();

    // Act
    MvcTestResult result = mvc.get().uri(HOURS, unknown).exchange();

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
  @DisplayName("AC-8: an inactive store is 404 with a body identical to the unknown-id body")
  void inactiveStoreIs404LikeUnknown() throws Exception {
    // Arrange
    jdbcTemplate.update(INSERT_STORE, "Bakeby Test Hours Inactive", "test-hours-inactive", false);
    jdbcTemplate.update(INSERT_OPEN_MONDAY_TO_SATURDAY, "test-hours-inactive");
    UUID inactive = storeId("test-hours-inactive");
    String unknownBody =
        mvc.get().uri(HOURS, UUID.randomUUID()).exchange().getResponse().getContentAsString();

    // Act
    MvcTestResult result = mvc.get().uri(HOURS, inactive).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().isStrictlyEqualTo(unknownBody);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Store not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(inactive.toString(), "Bakeby Test Hours");
  }

  @ParameterizedTest(name = "[{index}] /api/v1/stores/{0}/operating-hours is rejected")
  @CsvSource({"abc,abc", "123,123", "%3Cscript%3E,script"})
  @DisplayName("AC-11: a storeId that is not a UUID is 400 VALIDATION_FAILED, value not echoed")
  void malformedStoreIdIs400(String rawPathSegment, String echoFragment) {
    // Act
    MvcTestResult result =
        mvc.get()
            .uri(URI.create("/api/v1/stores/" + rawPathSegment + "/operating-hours"))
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
