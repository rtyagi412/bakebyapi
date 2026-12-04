package com.techspree.bakebyapi.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import com.techspree.bakebyapi.catalog.entity.StoreOperatingHours;
import java.time.LocalTime;
import java.util.List;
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
class StoreOperatingHoursRepositoryTest {

  @Autowired private StoreOperatingHoursRepository storeOperatingHoursRepository;

  @Autowired private JdbcTemplate jdbcTemplate;

  private UUID storeIdForCode(String code) {
    return jdbcTemplate.queryForObject("SELECT id FROM stores WHERE code = ?", UUID.class, code);
  }

  @Test
  @DisplayName(
      "AC-16: StoreOperatingHours validates under ddl-auto validate and maps sector-15's seed rows"
          + " in day order")
  void entityMapsSeedRowsInDayOrder() {
    // Arrange
    UUID sector15Id = storeIdForCode("sector-15");

    // Act
    List<StoreOperatingHours> hours =
        storeOperatingHoursRepository.findByStoreIdOrderByDayOfWeek(sector15Id);

    // Assert
    assertThat(hours).hasSize(7);
    assertThat(hours)
        .extracting(StoreOperatingHours::getDayOfWeek)
        .containsExactly(
            (short) 1, (short) 2, (short) 3, (short) 4, (short) 5, (short) 6, (short) 7);
    assertThat(hours).extracting(StoreOperatingHours::isClosed).containsOnly(false);
    assertThat(hours)
        .extracting(StoreOperatingHours::getOpeningTime)
        .containsOnly(LocalTime.of(9, 0));
    assertThat(hours)
        .extracting(StoreOperatingHours::getClosingTime)
        .containsOnly(LocalTime.of(21, 0));
    assertThat(hours)
        .extracting(StoreOperatingHours::getId)
        .doesNotContainNull()
        .doesNotHaveDuplicates();
    assertThat(hours).allSatisfy(row -> assertThat(row.getStore().getId()).isEqualTo(sector15Id));
  }

  @Test
  @DisplayName("AC-16: a closed Sunday row maps with closed == true and null times")
  void closedRowMapsNullTimes() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
            + " VALUES ('Bakeby Closed Sunday', 'test-closed-sun', '1 Test Road', 'Faridabad',"
            + " 'Haryana', '121001', '+91 129 4000 9998', TRUE)");
    UUID storeId = storeIdForCode("test-closed-sun");
    jdbcTemplate.update(
        "INSERT INTO store_operating_hours (store_id, day_of_week, opening_time, closing_time,"
            + " is_closed) VALUES (?, 7, NULL, NULL, TRUE)",
        storeId);

    // Act
    List<StoreOperatingHours> hours =
        storeOperatingHoursRepository.findByStoreIdOrderByDayOfWeek(storeId);

    // Assert
    assertThat(hours).hasSize(1);
    StoreOperatingHours sunday = hours.getFirst();
    assertThat(sunday.getDayOfWeek()).isEqualTo((short) 7);
    assertThat(sunday.isClosed()).isTrue();
    assertThat(sunday.getOpeningTime()).isNull();
    assertThat(sunday.getClosingTime()).isNull();
  }

  @Test
  @DisplayName("AC-16: the lookup by store can use uq_store_operating_hours_store_id_day_of_week")
  void lookupByStoreUsesUniqueIndex() {
    // Arrange
    UUID sector15Id = storeIdForCode("sector-15");
    jdbcTemplate.execute("SET LOCAL enable_seqscan = off");

    // Act
    List<String> plan =
        jdbcTemplate.queryForList(
            "EXPLAIN SELECT * FROM store_operating_hours WHERE store_id = '"
                + sector15Id
                + "' ORDER BY day_of_week",
            String.class);

    // Assert
    assertThat(String.join("\n", plan)).contains("uq_store_operating_hours_store_id_day_of_week");
  }
}
