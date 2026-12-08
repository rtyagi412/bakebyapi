package com.techspree.bakebyapi.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import com.techspree.bakebyapi.catalog.entity.Category;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class CategoryRepositoryTest {

  @Autowired private CategoryRepository categoryRepository;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Value("${spring.jpa.hibernate.ddl-auto}")
  private String ddlAuto;

  @Test
  @DisplayName(
      "AC-12: Flyway creates idx_categories_display_order_name as a partial index on"
          + " categories (display_order, name) WHERE is_active")
  void migrationCreatesPartialDisplayOrderIndex() {
    // Arrange
    String sql =
        "SELECT tablename, indexdef FROM pg_indexes WHERE schemaname = current_schema()"
            + " AND indexname = 'idx_categories_display_order_name'";

    // Act
    List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

    // Assert
    assertThat(rows).hasSize(1);
    assertThat(rows.getFirst()).containsEntry("tablename", "categories");
    assertThat((String) rows.getFirst().get("indexdef"))
        .isEqualTo(
            "CREATE INDEX idx_categories_display_order_name ON public.categories"
                + " USING btree (display_order, name) WHERE is_active");
  }

  @Test
  @DisplayName("AC-12: listing active categories in order can use the display order index")
  void activeOrderCanUseTheIndex() {
    // Arrange
    jdbcTemplate.execute("SET LOCAL enable_seqscan = off");

    // Act
    List<String> plan =
        jdbcTemplate.queryForList(
            "EXPLAIN SELECT * FROM categories WHERE is_active ORDER BY display_order, name",
            String.class);

    // Assert
    assertThat(String.join("\n", plan)).contains("idx_categories_display_order_name");
  }

  @Test
  @DisplayName(
      "AC-12: Category entity validates under ddl-auto validate and maps the cakes seed row")
  void categoryEntityMapsSeedRow() {
    // Arrange
    UUID cakesId =
        jdbcTemplate.queryForObject("SELECT id FROM categories WHERE slug = 'cakes'", UUID.class);

    // Act
    Category cakes = categoryRepository.findById(cakesId).orElseThrow();

    // Assert
    assertThat(ddlAuto).isEqualTo("validate");
    assertThat(cakes.getId()).isEqualTo(cakesId);
    assertThat(cakes.getName()).isEqualTo("Cakes");
    assertThat(cakes.getSlug()).isEqualTo("cakes");
    assertThat(cakes.getDescription()).isEqualTo("Celebration and everyday cakes.");
    assertThat(cakes.getImageUrl()).isEqualTo("1");
    assertThat(cakes.getDisplayOrder()).isEqualTo(1);
    assertThat(cakes.isActive()).isTrue();
    assertThat(cakes.getCreatedAt()).isNotNull();
    assertThat(cakes.getUpdatedAt()).isNotNull();
  }

  @Test
  @DisplayName("AC-12 (supports AC-2 to AC-4): active categories only, by display order then name")
  void findsActiveInDisplayOrderThenName() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO categories (name, slug, display_order, is_active) VALUES"
            + " ('Wraps', 'wraps', 3, TRUE),"
            + " ('Bagels', 'bagels', 3, TRUE),"
            + " ('Zucchini Loaves', 'zucchini-loaves', 0, TRUE),"
            + " ('Archived', 'archived', 0, FALSE)");

    // Act
    List<Category> categories = categoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc();

    // Assert
    assertThat(categories)
        .extracting(Category::getName)
        .containsExactly(
            "Zucchini Loaves",
            "Cakes",
            "Pastries",
            "Bagels",
            "Breads",
            "Wraps",
            "Cookies",
            "Desserts");
  }

  @Test
  @DisplayName("AC-12 (supports AC-5): no active category gives an empty list")
  void findsNothingWhenNoCategoryIsActive() {
    // Arrange
    jdbcTemplate.update("UPDATE categories SET is_active = FALSE");

    // Act
    List<Category> categories = categoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc();

    // Assert
    assertThat(categories).isEmpty();
  }

  @Test
  @DisplayName("AC-12 (supports AC-7): absent description and image map to null")
  void mapsAbsentDescriptionAndImageAsNull() {
    // Arrange
    jdbcTemplate.update("INSERT INTO categories (name, slug) VALUES ('Plain', 'plain')");
    UUID plainId =
        jdbcTemplate.queryForObject("SELECT id FROM categories WHERE slug = 'plain'", UUID.class);

    // Act
    Category plain = categoryRepository.findByIdAndActiveTrue(plainId).orElseThrow();

    // Assert
    assertThat(plain.getDescription()).isNull();
    assertThat(plain.getImageUrl()).isNull();
  }

  @Test
  @DisplayName(
      "AC-12 (supports AC-8, AC-9): findByIdAndActiveTrue is empty for inactive or unknown ids")
  void findByIdAndActiveTrueIsEmptyForInactiveOrUnknown() {
    // Arrange
    jdbcTemplate.update(
        "INSERT INTO categories (name, slug, is_active) VALUES ('Archived', 'archived', FALSE)");
    UUID cakesId =
        jdbcTemplate.queryForObject("SELECT id FROM categories WHERE slug = 'cakes'", UUID.class);
    UUID inactiveId =
        jdbcTemplate.queryForObject(
            "SELECT id FROM categories WHERE slug = 'archived'", UUID.class);

    // Act
    Optional<Category> active = categoryRepository.findByIdAndActiveTrue(cakesId);
    Optional<Category> inactive = categoryRepository.findByIdAndActiveTrue(inactiveId);
    Optional<Category> unknown = categoryRepository.findByIdAndActiveTrue(UUID.randomUUID());

    // Assert
    assertThat(active).map(Category::getSlug).contains("cakes");
    assertThat(inactive).isEmpty();
    assertThat(unknown).isEmpty();
  }
}
