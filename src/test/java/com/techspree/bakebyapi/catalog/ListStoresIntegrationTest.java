package com.techspree.bakebyapi.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import java.util.UUID;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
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
class ListStoresIntegrationTest {

  private static final String STORES = "/api/v1/stores";

  @Autowired private MockMvcTester mvc;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  @DisplayName("AC-1: GET /api/v1/stores without Authorization is 200 application/json")
  void publicCallReturnsJson() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
  }

  @Test
  @DisplayName("AC-2: lists the 11 seeded active stores with default page info")
  void listsAllActiveSeedStoresWithPageInfo() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().hasSize(11);
    assertThat(result).bodyJson().extractingPath("$.page.number").isEqualTo(0);
    assertThat(result).bodyJson().extractingPath("$.page.size").isEqualTo(20);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(11);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(1);
  }

  @Test
  @DisplayName("AC-3: stores are sorted by name, first Bakeby Ballabgarh, last Bakeby Sector 9")
  void sortsByName() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES).exchange();

    // Assert
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].name")
        .asArray()
        .containsExactly(
            "Bakeby Ballabgarh",
            "Bakeby Greenfield Colony",
            "Bakeby NIT",
            "Bakeby Old Faridabad",
            "Bakeby Sector 15",
            "Bakeby Sector 16",
            "Bakeby Sector 21C",
            "Bakeby Sector 28",
            "Bakeby Sector 37",
            "Bakeby Sector 86",
            "Bakeby Sector 9");
  }

  @Test
  @DisplayName("AC-4: an inactive store is not listed and totalElements stays 11")
  void excludesInactiveStore() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
            + " VALUES ('Bakeby Closed', 'closed-1', '1 Closed Road', 'Faridabad', 'Haryana',"
            + " '121007', '+91 129 4000 9999', FALSE)");

    // Act
    MvcTestResult result = mvc.get().uri(STORES).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(11);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().hasSize(11);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].code")
        .asArray()
        .doesNotContain("closed-1");
    assertThat(result).bodyText().doesNotContain("Bakeby Closed");
  }

  @Test
  @DisplayName(
      "AC-5: each item has exactly the nine spec fields; id is a UUID; sector-16 line 2 null")
  void itemHasExactlyTheSpecFields() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES).exchange();

    // Assert
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data")
        .asArray()
        .hasSize(11)
        .allSatisfy(item ->
            assertThat(item)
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
                    "phone"));
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].id")
        .asArray()
        .allSatisfy(
            id -> assertThatCode(() -> UUID.fromString((String) id)).doesNotThrowAnyException());
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[?(@.code == 'sector-16')]")
        .asArray()
        .singleElement()
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsEntry("name", "Bakeby Sector 16")
        .containsEntry("addressLine1", "SCO 24, Sector 16 Market")
        .containsEntry("addressLine2", null)
        .containsEntry("pincode", "121002")
        .containsEntry("phone", "+91 129 4000 1002");
  }

  @Test
  @DisplayName("AC-6: the response carries no internal or sensitive fields")
  void responseHasNoInternalOrSensitiveFields() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyText()
        .isNotBlank()
        .doesNotContain(
            "isActive",
            "createdAt",
            "updatedAt",
            "deliveryFee",
            "minimumOrderAmount",
            "password",
            "hash",
            "secret");
  }

  @Test
  @DisplayName("AC-12: page=1&size=5 returns the 6th to 10th stores by name and page info")
  void secondPageOfFive() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES + "?page=1&size=5").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].name")
        .asArray()
        .containsExactly(
            "Bakeby Sector 16",
            "Bakeby Sector 21C",
            "Bakeby Sector 28",
            "Bakeby Sector 37",
            "Bakeby Sector 86");
    assertThat(result).bodyJson().extractingPath("$.page.number").isEqualTo(1);
    assertThat(result).bodyJson().extractingPath("$.page.size").isEqualTo(5);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(11);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(3);
  }

  @Test
  @DisplayName("AC-13: a page beyond the end is 200 with empty data and totalElements 11")
  void pageBeyondEndIsEmpty() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES + "?page=5&size=20").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertThat(result).bodyJson().extractingPath("$.page.number").isEqualTo(5);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(11);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(1);
  }

  @Test
  @DisplayName("AC-7: pincode=121007 returns only sector-15")
  void pincodeReturnsStoresThatDeliverThere() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES + "?pincode=121007").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].code")
        .asArray()
        .containsExactly("sector-15");
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(1);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(1);
  }

  @Test
  @DisplayName("AC-8: pincode=121001 returns only nit-1, not sector-21c located there")
  void storeLocatedInPincodeButNotDeliveringIsExcluded() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES + "?pincode=121001").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].code")
        .asArray()
        .containsExactly("nit-1");
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(1);
  }

  @Test
  @DisplayName("AC-9: pincode=121004 (ballabgarh zone inactive) is 200 with empty data")
  void inactiveZoneIsExcluded() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES + "?pincode=121004").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(0);
  }

  @Test
  @DisplayName("AC-10: pincode=999999 is 200 with empty data and totalElements 0")
  void unknownPincodeIsEmpty() {
    // Act
    MvcTestResult result = mvc.get().uri(STORES + "?pincode=999999").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertThat(result).bodyJson().extractingPath("$.page.number").isEqualTo(0);
    assertThat(result).bodyJson().extractingPath("$.page.size").isEqualTo(20);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(0);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(0);
  }

  @Test
  @DisplayName("AC-11: an inactive store with an active zone for 121007 is not listed")
  void inactiveStoreWithActiveZoneIsExcluded() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
            + " VALUES ('Bakeby Closed', 'closed-1', '1 Closed Road', 'Faridabad', 'Haryana',"
            + " '121007', '+91 129 4000 9999', FALSE)");
    jdbcTemplate.update(
        "INSERT INTO store_delivery_zones (store_id, pincode, delivery_fee,"
            + " minimum_order_amount, is_active) VALUES ((SELECT id FROM stores WHERE code ="
            + " 'closed-1'), '121007', 0.00, 299.00, TRUE)");

    // Act
    MvcTestResult result = mvc.get().uri(STORES + "?pincode=121007").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].code")
        .asArray()
        .containsExactly("sector-15");
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(1);
    assertThat(result).bodyText().doesNotContain("Bakeby Closed");
  }
}
