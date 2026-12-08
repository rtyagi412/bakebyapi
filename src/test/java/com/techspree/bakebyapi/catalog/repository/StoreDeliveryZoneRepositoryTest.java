package com.techspree.bakebyapi.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import com.techspree.bakebyapi.catalog.entity.StoreDeliveryZone;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class StoreDeliveryZoneRepositoryTest {

  @Autowired private StoreDeliveryZoneRepository storeDeliveryZoneRepository;

  @Autowired private JdbcTemplate jdbcTemplate;

  private UUID storeIdForCode(String code) {
    return jdbcTemplate.queryForObject("SELECT id FROM stores WHERE code = ?", UUID.class, code);
  }

  @Test
  @DisplayName(
      "AC-2: StoreDeliveryZone validates under ddl-auto validate and the seeded sector-15 / 121006"
          + " zone returns exact fee and minimum")
  void findsSeededActiveZoneWithExactMoney() {
    // Arrange
    UUID sector15Id = storeIdForCode("sector-15");

    // Act
    Optional<StoreDeliveryZone> zone =
        storeDeliveryZoneRepository.findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue(
            sector15Id, "121006");

    // Assert
    assertThat(zone).isPresent();
    assertThat(zone.get().getPincode()).isEqualTo("121006");
    assertThat(zone.get().getDeliveryFee()).isEqualByComparingTo(new BigDecimal("40.00"));
    assertThat(zone.get().getMinimumOrderAmount()).isEqualByComparingTo(new BigDecimal("499.00"));
    assertThat(zone.get().isActive()).isTrue();
    assertThat(zone.get().getStore().getId()).isEqualTo(sector15Id);
  }

  @Test
  @DisplayName("AC-9: an inactive zone (ballabgarh / 121004) is not found")
  void emptyForInactiveZone() {
    // Arrange
    UUID ballabgarhId = storeIdForCode("ballabgarh");

    // Act
    Optional<StoreDeliveryZone> zone =
        storeDeliveryZoneRepository.findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue(
            ballabgarhId, "121004");

    // Assert
    assertThat(zone).isEmpty();
  }

  @Test
  @DisplayName("AC-8: a pincode the store does not serve (sector-15 / 121001) is not found")
  void emptyForPincodeTheStoreDoesNotServe() {
    // Arrange
    UUID sector15Id = storeIdForCode("sector-15");

    // Act
    Optional<StoreDeliveryZone> zone =
        storeDeliveryZoneRepository.findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue(
            sector15Id, "121001");

    // Assert
    assertThat(zone).isEmpty();
  }

  @Test
  @DisplayName("AC-7: an active zone of an inactive store is not found")
  void emptyForInactiveStore() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
            + " VALUES ('Bakeby Inactive Zone', 'test-inactive-zone', '1 Test Road', 'Faridabad',"
            + " 'Haryana', '121001', '+91 129 4000 9997', FALSE)");
    UUID storeId = storeIdForCode("test-inactive-zone");
    jdbcTemplate.update(
        "INSERT INTO store_delivery_zones (store_id, pincode, delivery_fee, minimum_order_amount,"
            + " is_active) VALUES (?, '121001', 10.00, 100.00, TRUE)",
        storeId);

    // Act
    Optional<StoreDeliveryZone> zone =
        storeDeliveryZoneRepository.findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue(
            storeId, "121001");

    // Assert
    assertThat(zone).isEmpty();
  }

  @Test
  @DisplayName("AC-6: an unknown store id is not found")
  void emptyForUnknownStore() {
    // Arrange
    UUID unknownStoreId = UUID.randomUUID();

    // Act
    Optional<StoreDeliveryZone> zone =
        storeDeliveryZoneRepository.findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue(
            unknownStoreId, "121006");

    // Assert
    assertThat(zone).isEmpty();
  }
}
