package com.techspree.bakebyapi.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import com.techspree.bakebyapi.catalog.entity.Store;
import java.util.List;
import java.util.Map;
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
}
