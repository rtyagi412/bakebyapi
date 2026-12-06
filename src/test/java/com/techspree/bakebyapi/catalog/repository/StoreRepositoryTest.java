package com.techspree.bakebyapi.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import com.techspree.bakebyapi.catalog.entity.Store;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class StoreRepositoryTest {

  @Autowired private StoreRepository storeRepository;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  @DisplayName(
      "AC-20: Flyway creates idx_stores_name as a partial index on stores (name) WHERE is_active")
  void migrationsCreatePartialNameIndex() {
    // Arrange
    String sql =
        "SELECT tablename, indexdef FROM pg_indexes WHERE schemaname = current_schema()"
            + " AND indexname = 'idx_stores_name'";

    // Act
    List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

    // Assert
    assertThat(rows).hasSize(1);
    assertThat(rows.getFirst()).containsEntry("tablename", "stores");
    assertThat((String) rows.getFirst().get("indexdef"))
        .contains("ON public.stores")
        .contains("(name)")
        .contains("WHERE is_active");
  }

  @Test
  @DisplayName(
      "AC-20: Store entity validates under ddl-auto validate and maps the sector-16 seed row")
  void storeEntityMapsSeedRow() {
    // Arrange
    Sort byName = Sort.by("name", "code");

    // Act
    Store sector16 =
        storeRepository.findAll(byName).stream()
            .filter(store -> "sector-16".equals(store.getCode()))
            .findFirst()
            .orElseThrow();

    // Assert
    assertThat(sector16.getId()).isNotNull();
    assertThat(sector16.getName()).isEqualTo("Bakeby Sector 16");
    assertThat(sector16.getAddressLine1()).isEqualTo("SCO 24, Sector 16 Market");
    assertThat(sector16.getAddressLine2()).isNull();
    assertThat(sector16.getCity()).isEqualTo("Faridabad");
    assertThat(sector16.getState()).isEqualTo("Haryana");
    assertThat(sector16.getPincode()).isEqualTo("121002");
    assertThat(sector16.getPhone()).isEqualTo("+91 129 4000 1002");
    assertThat(sector16.isActive()).isTrue();
    assertThat(sector16.getCreatedAt()).isNotNull();
    assertThat(sector16.getUpdatedAt()).isNotNull();
  }

  @Test
  @DisplayName("AC-20: findByActiveTrue excludes inactive stores and sorts by name")
  void findByActiveTrueExcludesInactiveAndSortsByName() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
            + " VALUES ('Bakeby Closed', 'closed-1', '1 Closed Road', 'Faridabad', 'Haryana',"
            + " '121007', '+91 129 4000 9999', FALSE)");

    // Act
    Page<Store> page =
        storeRepository.findByActiveTrue(PageRequest.of(0, 20, Sort.by("name", "code")));

    // Assert
    assertThat(page.getTotalElements()).isEqualTo(11);
    assertThat(page.getContent()).hasSize(11);
    assertThat(page.getContent().getFirst().getName()).isEqualTo("Bakeby Ballabgarh");
    assertThat(page.getContent().getLast().getName()).isEqualTo("Bakeby Sector 9");
    assertThat(page.getContent()).extracting(Store::getCode).doesNotContain("closed-1");
    assertThat(page.getContent()).allMatch(Store::isActive);
    assertThat(page.getContent()).extracting(Store::getName).isSortedAccordingTo(String::compareTo);
  }

  @Test
  @DisplayName("AC-20: listing active stores by name can use idx_stores_name")
  void activeNameOrderUsesNameIndex() {
    // Arrange
    jdbcTemplate.execute("SET LOCAL enable_seqscan = off");

    // Act
    List<String> plan =
        jdbcTemplate.queryForList(
            "EXPLAIN SELECT * FROM stores WHERE is_active ORDER BY name", String.class);

    // Assert
    assertThat(String.join("\n", plan)).contains("idx_stores_name");
  }

  @Test
  @DisplayName("AC-7, AC-9: findActiveDeliveringTo uses active zones only, each store once")
  void findActiveDeliveringToUsesActiveZonesOnly() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO store_delivery_zones (store_id, pincode, delivery_fee,"
            + " minimum_order_amount, is_active) VALUES ((SELECT id FROM stores WHERE code ="
            + " 'sector-9'), '121007', 20.00, 299.00, TRUE)");

    // Act
    Page<Store> delivering121007 =
        storeRepository.findActiveDeliveringTo("121007", PageRequest.of(0, 20));
    Page<Store> delivering121004 =
        storeRepository.findActiveDeliveringTo("121004", PageRequest.of(0, 20));
    Page<Store> firstOfOne = storeRepository.findActiveDeliveringTo("121007", PageRequest.of(0, 1));

    // Assert
    assertThat(delivering121007.getContent())
        .extracting(Store::getCode)
        .containsExactly("sector-15", "sector-9");
    assertThat(delivering121007.getTotalElements()).isEqualTo(2);
    assertThat(delivering121004.getContent()).isEmpty();
    assertThat(delivering121004.getTotalElements()).isZero();
    assertThat(firstOfOne.getContent()).extracting(Store::getCode).containsExactly("sector-15");
    assertThat(firstOfOne.getTotalElements()).isEqualTo(2);
    assertThat(firstOfOne.getTotalPages()).isEqualTo(2);
  }

  @Test
  @DisplayName("AC-21: the zone pincode lookup can use idx_store_delivery_zones_pincode")
  void pincodeFilterUsesZonePincodeIndex() {
    // Arrange
    jdbcTemplate.execute("SET LOCAL enable_seqscan = off");

    // Act
    List<String> plan =
        jdbcTemplate.queryForList(
            "EXPLAIN SELECT 1 FROM store_delivery_zones z WHERE z.pincode = '121007'"
                + " AND z.is_active",
            String.class);

    // Assert
    assertThat(String.join("\n", plan)).contains("idx_store_delivery_zones_pincode");
  }

  @Test
  @DisplayName("AC-16: findByIdAndActiveTrue finds an active store only")
  void findByIdAndActiveTrueFindsActiveOnly() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
            + " VALUES ('Bakeby Closed', 'closed-1', '1 Closed Road', 'Faridabad', 'Haryana',"
            + " '121007', '+91 129 4000 9999', FALSE)");
    UUID sector15Id =
        jdbcTemplate.queryForObject("SELECT id FROM stores WHERE code = 'sector-15'", UUID.class);
    UUID inactiveId =
        jdbcTemplate.queryForObject("SELECT id FROM stores WHERE code = 'closed-1'", UUID.class);

    // Act
    Optional<Store> active = storeRepository.findByIdAndActiveTrue(sector15Id);
    Optional<Store> unknown = storeRepository.findByIdAndActiveTrue(UUID.randomUUID());
    Optional<Store> inactive = storeRepository.findByIdAndActiveTrue(inactiveId);

    // Assert
    assertThat(active).isPresent();
    assertThat(active.get().getId()).isEqualTo(sector15Id);
    assertThat(active.get().getCode()).isEqualTo("sector-15");
    assertThat(unknown).isEmpty();
    assertThat(inactive).isEmpty();
  }

  @Test
  @DisplayName("B1: existsByIdAndActiveTrue is true only for active stores")
  void existsByIdAndActiveTrueIsTrueOnlyForActiveStores() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO stores (name, code, address_line_1, city, state, pincode, phone, is_active)"
            + " VALUES ('Bakeby Closed', 'closed-2', '1 Closed Road', 'Faridabad', 'Haryana',"
            + " '121007', '+91 129 4000 9998', FALSE)");
    UUID sector15Id =
        jdbcTemplate.queryForObject("SELECT id FROM stores WHERE code = 'sector-15'", UUID.class);
    UUID inactiveId =
        jdbcTemplate.queryForObject("SELECT id FROM stores WHERE code = 'closed-2'", UUID.class);

    // Act
    boolean active = storeRepository.existsByIdAndActiveTrue(sector15Id);
    boolean unknown = storeRepository.existsByIdAndActiveTrue(UUID.randomUUID());
    boolean inactive = storeRepository.existsByIdAndActiveTrue(inactiveId);

    // Assert
    assertThat(active).isTrue();
    assertThat(unknown).isFalse();
    assertThat(inactive).isFalse();
  }
}
