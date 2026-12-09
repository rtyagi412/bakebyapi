package com.techspree.bakebyapi.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import com.techspree.bakebyapi.catalog.entity.Allergen;
import com.techspree.bakebyapi.catalog.entity.Product;
import com.techspree.bakebyapi.catalog.entity.ProductAllergen;
import com.techspree.bakebyapi.catalog.entity.ProductVariant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class ProductRepositoryTest {

  private static final Pageable FIRST_PAGE = PageRequest.of(0, 20);

  // A full first page makes Spring Data run the count query instead of counting the rows.
  private static final Pageable ONE_PER_PAGE = PageRequest.of(0, 1);

  @Autowired private ProductRepository productRepository;

  @Autowired private TestEntityManager entityManager;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Value("${spring.jpa.hibernate.ddl-auto}")
  private String ddlAuto;

  @Test
  @DisplayName(
      "AC-27: Flyway creates idx_products_name as a partial index on products (name, id)"
          + " WHERE is_active")
  void migrationCreatesPartialNameIndex() {
    // Arrange
    String sql =
        "SELECT tablename, indexdef FROM pg_indexes WHERE schemaname = current_schema()"
            + " AND indexname = 'idx_products_name'";

    // Act
    List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

    // Assert
    assertThat(rows).hasSize(1);
    assertThat(rows.getFirst()).containsEntry("tablename", "products");
    assertThat((String) rows.getFirst().get("indexdef"))
        .isEqualTo(
            "CREATE INDEX idx_products_name ON public.products USING btree (name, id)"
                + " WHERE is_active");
  }

  @Test
  @DisplayName("AC-27: an ordered query over active products can use the name index")
  void activeNameOrderCanUseTheIndex() {
    // Arrange
    jdbcTemplate.execute("SET LOCAL enable_seqscan = off");

    // Act
    List<String> plan =
        jdbcTemplate.queryForList(
            "EXPLAIN SELECT * FROM products WHERE is_active ORDER BY name, id", String.class);

    // Assert
    assertThat(String.join("\n", plan)).contains("idx_products_name");
  }

  @Test
  @DisplayName("AC-27: the four new entities validate and map seed rows")
  void productEntitiesMapSeedRows() {
    // Arrange
    UUID productId = productId("walnut-brownie");
    UUID variantId =
        jdbcTemplate.queryForObject(
            "SELECT id FROM product_variants WHERE sku = 'dessert-walnut-brownie-1pc'", UUID.class);
    UUID allergenId =
        jdbcTemplate.queryForObject("SELECT id FROM allergens WHERE name = 'Eggs'", UUID.class);
    UUID linkId =
        jdbcTemplate.queryForObject(
            "SELECT id FROM product_allergens WHERE product_id = ? AND allergen_id = ?",
            UUID.class,
            productId,
            allergenId);

    // Act
    Product product = entityManager.find(Product.class, productId);
    ProductVariant variant = entityManager.find(ProductVariant.class, variantId);
    Allergen allergen = entityManager.find(Allergen.class, allergenId);
    ProductAllergen link = entityManager.find(ProductAllergen.class, linkId);

    // Assert
    assertThat(ddlAuto).isEqualTo("validate");

    assertThat(product.getName()).isEqualTo("Walnut Brownie");
    assertThat(product.getSlug()).isEqualTo("walnut-brownie");
    assertThat(product.getDescription()).isEqualTo("Fudgy brownie with walnuts, made with eggs.");
    assertThat(product.getImageUrl()).isEqualTo("109");
    assertThat(product.isVegetarian()).isFalse();
    assertThat(product.isActive()).isTrue();
    assertThat(product.getCategory().getSlug()).isEqualTo("desserts");
    assertThat(product.getCreatedAt()).isNotNull();
    assertThat(product.getUpdatedAt()).isNotNull();

    assertThat(variant.getName()).isEqualTo("Single");
    assertThat(variant.getSku()).isEqualTo("dessert-walnut-brownie-1pc");
    assertThat(variant.getPrice()).isEqualTo(new BigDecimal("110.00"));
    assertThat(variant.isActive()).isTrue();
    assertThat(variant.getProduct().getId()).isEqualTo(productId);

    assertThat(allergen.getName()).isEqualTo("Eggs");
    assertThat(allergen.getDescription()).isEqualTo("Whole eggs, whites, yolks and egg powder.");

    assertThat(link.getProduct().getId()).isEqualTo(productId);
    assertThat(link.getAllergen().getId()).isEqualTo(allergenId);
  }

  @Test
  @DisplayName(
      "AC-27 (supports AC-2): no filters give all 10 products with category and from-price")
  void findsVisibleSummariesWithNoFilters() {
    // Arrange
    UUID cakesId = categoryId("cakes");
    UUID truffleId = productId("chocolate-truffle-cake");

    // Act
    Page<ProductSummary> page = productRepository.findVisibleByNameAsc(null, null, "%", FIRST_PAGE);

    // Assert
    assertThat(page.getTotalElements()).isEqualTo(10);
    assertThat(page.getContent())
        .hasSize(10)
        .allSatisfy(summary -> {
          assertThat(summary.categoryId()).isNotNull();
          assertThat(summary.categoryName()).isNotBlank();
          assertThat(summary.categorySlug()).isNotBlank();
          assertThat(summary.fromPrice()).isPositive();
        });
    assertThat(page.getContent())
        .filteredOn(summary -> summary.id().equals(truffleId))
        .containsExactly(
            new ProductSummary(
                truffleId,
                "Chocolate Truffle Cake",
                "chocolate-truffle-cake",
                "Eggless chocolate sponge layered with truffle cream.",
                "101",
                true,
                cakesId,
                "Cakes",
                "cakes",
                new BigDecimal("550.00")));
  }

  @Test
  @DisplayName("AC-27 (supports AC-4): a category id filters rows and count in all four queries")
  void filtersByCategoryInEveryOrder() {
    // Arrange
    UUID cakesId = categoryId("cakes");

    // Act
    Page<ProductSummary> nameAsc =
        productRepository.findVisibleByNameAsc(cakesId, null, "%", ONE_PER_PAGE);
    Page<ProductSummary> nameDesc =
        productRepository.findVisibleByNameDesc(cakesId, null, "%", ONE_PER_PAGE);
    Page<ProductSummary> priceAsc =
        productRepository.findVisibleByPriceAsc(cakesId, null, "%", ONE_PER_PAGE);
    Page<ProductSummary> priceDesc =
        productRepository.findVisibleByPriceDesc(cakesId, null, "%", ONE_PER_PAGE);

    // Assert
    assertThat(List.of(nameAsc, nameDesc, priceAsc, priceDesc))
        .extracting(Page::getTotalElements)
        .containsExactly(2L, 2L, 2L, 2L);
    assertThat(nameAsc.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Chocolate Truffle Cake");
    assertThat(nameDesc.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Classic Vanilla Sponge Cake");
    assertThat(priceAsc.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Classic Vanilla Sponge Cake");
    assertThat(priceDesc.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Chocolate Truffle Cake");
  }

  @Test
  @DisplayName(
      "AC-27 (supports AC-4 to AC-9): category, vegetarian and name pattern filter and combine")
  void filtersByCategoryVegetarianAndPattern() {
    // Arrange
    UUID cakesId = categoryId("cakes");

    // Act
    Page<ProductSummary> cakes =
        productRepository.findVisibleByNameAsc(cakesId, null, "%", FIRST_PAGE);
    Page<ProductSummary> unknownCategory =
        productRepository.findVisibleByNameAsc(UUID.randomUUID(), null, "%", FIRST_PAGE);
    Page<ProductSummary> nonVegetarian =
        productRepository.findVisibleByNameAsc(null, false, "%", ONE_PER_PAGE);
    Page<ProductSummary> vegetarian =
        productRepository.findVisibleByNameAsc(null, true, "%", ONE_PER_PAGE);
    Page<ProductSummary> upperCaseSearch =
        productRepository.findVisibleByNameAsc(null, null, "%CHOC%", FIRST_PAGE);
    Page<ProductSummary> descriptionOnlyWord =
        productRepository.findVisibleByNameAsc(null, null, "%truffle cream%", FIRST_PAGE);
    Page<ProductSummary> combined =
        productRepository.findVisibleByNameAsc(cakesId, true, "%cake%", FIRST_PAGE);

    // Assert
    assertThat(cakes.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Chocolate Truffle Cake", "Classic Vanilla Sponge Cake");
    assertThat(unknownCategory.getContent()).isEmpty();
    assertThat(unknownCategory.getTotalElements()).isZero();
    assertThat(nonVegetarian.getTotalElements()).isEqualTo(3);
    assertThat(vegetarian.getTotalElements()).isEqualTo(7);
    assertThat(productRepository.findVisibleByNameAsc(null, false, "%", FIRST_PAGE).getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Chicken Puff", "Classic Vanilla Sponge Cake", "Walnut Brownie");
    assertThat(upperCaseSearch.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Choco Chip Cookies", "Chocolate Truffle Cake");
    assertThat(descriptionOnlyWord.getContent()).isEmpty();
    assertThat(combined.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Chocolate Truffle Cake");
  }

  @Test
  @DisplayName("AC-27 (supports AC-8): escaped %, _ and \\ in the pattern match literally")
  void matchesEscapedWildcardsLiterally() {
    // Arrange
    insertProductWithVariant("Percent 100% Rye", "percent-rye");
    insertProductWithVariant("Under_score Bun", "underscore-bun");
    insertProductWithVariant("Back\\slash Roll", "backslash-roll");

    // Act
    Page<ProductSummary> percent =
        productRepository.findVisibleByNameAsc(null, null, "%\\%%", ONE_PER_PAGE);
    Page<ProductSummary> underscore =
        productRepository.findVisibleByNameAsc(null, null, "%\\_%", ONE_PER_PAGE);
    Page<ProductSummary> backslash =
        productRepository.findVisibleByNameAsc(null, null, "%\\\\%", ONE_PER_PAGE);

    // Assert
    assertThat(percent.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Percent 100% Rye");
    assertThat(percent.getTotalElements()).isEqualTo(1);
    assertThat(underscore.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Under_score Bun");
    assertThat(underscore.getTotalElements()).isEqualTo(1);
    assertThat(backslash.getContent())
        .extracting(ProductSummary::name)
        .containsExactly("Back\\slash Roll");
    assertThat(backslash.getTotalElements()).isEqualTo(1);
  }

  @Test
  @DisplayName("AC-27 (supports AC-2, AC-10, AC-11): orders by name and by from-price both ways")
  void ordersByNameAndPriceBothWays() {
    // Arrange
    String[] byName = {
      "Butter Croissant",
      "Chicken Puff",
      "Choco Chip Cookies",
      "Chocolate Truffle Cake",
      "Classic Vanilla Sponge Cake",
      "Garlic Bread",
      "Mango Mousse Cup",
      "Oat Raisin Cookies",
      "Walnut Brownie",
      "Whole Wheat Loaf"
    };

    // Act
    List<ProductSummary> nameAsc =
        productRepository.findVisibleByNameAsc(null, null, "%", FIRST_PAGE).getContent();
    List<ProductSummary> nameDesc =
        productRepository.findVisibleByNameDesc(null, null, "%", FIRST_PAGE).getContent();
    List<ProductSummary> priceAsc =
        productRepository.findVisibleByPriceAsc(null, null, "%", FIRST_PAGE).getContent();
    List<ProductSummary> priceDesc =
        productRepository.findVisibleByPriceDesc(null, null, "%", FIRST_PAGE).getContent();

    // Assert
    assertThat(nameAsc).extracting(ProductSummary::name).containsExactly(byName);
    assertThat(nameDesc)
        .extracting(ProductSummary::name)
        .containsExactlyElementsOf(List.of(byName).reversed());
    assertThat(priceAsc)
        .extracting(summary -> summary.fromPrice().intValueExact())
        .containsExactly(60, 70, 90, 110, 120, 130, 170, 180, 400, 550);
    assertThat(priceDesc)
        .extracting(summary -> summary.fromPrice().intValueExact())
        .containsExactly(550, 400, 180, 170, 130, 120, 110, 90, 70, 60);
  }

  @Test
  @DisplayName("AC-27 (supports AC-12): equal from-prices order by name in both directions")
  void ordersEqualPricesByName() {
    // Arrange: Walnut Brownie was seeded after Whole Wheat Loaf, so id order differs from name
    // order
    jdbcTemplate.update(
        "UPDATE product_variants SET price = 60.00 WHERE sku = 'dessert-walnut-brownie-1pc'");

    // Act
    List<ProductSummary> priceAsc =
        productRepository.findVisibleByPriceAsc(null, null, "%", FIRST_PAGE).getContent();
    List<ProductSummary> priceDesc =
        productRepository.findVisibleByPriceDesc(null, null, "%", FIRST_PAGE).getContent();

    // Assert
    assertThat(priceAsc.subList(0, 2))
        .extracting(ProductSummary::name)
        .containsExactly("Walnut Brownie", "Whole Wheat Loaf");
    assertThat(priceDesc.subList(8, 10))
        .extracting(ProductSummary::name)
        .containsExactly("Walnut Brownie", "Whole Wheat Loaf");
  }

  @Test
  @DisplayName("AC-27 (supports AC-2, AC-10 to AC-12): equal names and prices order by id")
  void ordersEqualNamesById() {
    // Arrange: the higher id is inserted first
    UUID lowId = UUID.fromString("00000000-0000-7000-8000-000000000001");
    UUID highId = UUID.fromString("00000000-0000-7000-8000-000000000002");
    jdbcTemplate.update(
        "INSERT INTO products (id, category_id, name, slug) VALUES (?, ?, 'Twin Bun', 'twin-b'),"
            + " (?, ?, 'Twin Bun', 'twin-a')",
        highId,
        categoryId("breads"),
        lowId,
        categoryId("breads"));
    jdbcTemplate.update(
        "INSERT INTO product_variants (product_id, name, sku, price) VALUES"
            + " (?, 'Single', 'twin-high', 10.00), (?, 'Single', 'twin-low', 10.00)",
        highId,
        lowId);

    // Act
    List<ProductSummary> nameAsc =
        productRepository.findVisibleByNameAsc(null, null, "twin%", FIRST_PAGE).getContent();
    List<ProductSummary> nameDesc =
        productRepository.findVisibleByNameDesc(null, null, "twin%", FIRST_PAGE).getContent();
    List<ProductSummary> priceAsc =
        productRepository.findVisibleByPriceAsc(null, null, "twin%", FIRST_PAGE).getContent();
    List<ProductSummary> priceDesc =
        productRepository.findVisibleByPriceDesc(null, null, "twin%", FIRST_PAGE).getContent();

    // Assert
    assertThat(nameAsc).extracting(ProductSummary::id).containsExactly(lowId, highId);
    assertThat(nameDesc).extracting(ProductSummary::id).containsExactly(lowId, highId);
    assertThat(priceAsc).extracting(ProductSummary::id).containsExactly(lowId, highId);
    assertThat(priceDesc).extracting(ProductSummary::id).containsExactly(lowId, highId);
  }

  @Test
  @DisplayName("AC-27 (supports AC-18): from-price ignores inactive variants")
  void fromPriceIgnoresInactiveVariants() {
    // Arrange
    jdbcTemplate.update(
        "UPDATE product_variants SET is_active = FALSE WHERE sku = 'bread-whole-wheat-400g'");

    // Act
    List<ProductSummary> priceAsc =
        productRepository.findVisibleByPriceAsc(null, null, "%", FIRST_PAGE).getContent();

    // Assert
    assertThat(priceAsc.subList(0, 4))
        .extracting(ProductSummary::name, summary -> summary.fromPrice().intValueExact())
        .containsExactly(
            tuple("Chicken Puff", 70),
            tuple("Butter Croissant", 90),
            tuple("Walnut Brownie", 110),
            tuple("Whole Wheat Loaf", 110));
  }

  @Test
  @DisplayName(
      "AC-27 (supports AC-21): inactive products, inactive categories and products without an"
          + " active variant are neither returned nor counted")
  void hidesInactiveAndVariantlessProducts() {
    // Arrange
    jdbcTemplate.update("UPDATE products SET is_active = FALSE WHERE slug = 'butter-croissant'");
    jdbcTemplate.update("UPDATE categories SET is_active = FALSE WHERE slug = 'desserts'");
    jdbcTemplate.update(
        "UPDATE product_variants SET is_active = FALSE WHERE product_id = ?",
        productId("garlic-bread"));
    jdbcTemplate.update(
        "INSERT INTO products (category_id, name, slug) VALUES (?, 'No Variant Bun', 'no-variant')",
        categoryId("breads"));

    // Act
    Page<ProductSummary> all = productRepository.findVisibleByNameAsc(null, null, "%", FIRST_PAGE);
    Page<ProductSummary> counted =
        productRepository.findVisibleByNameAsc(null, null, "%", ONE_PER_PAGE);
    Page<ProductSummary> inactiveCategory =
        productRepository.findVisibleByNameAsc(categoryId("desserts"), null, "%", FIRST_PAGE);

    // Assert
    assertThat(all.getContent())
        .extracting(ProductSummary::name)
        .containsExactly(
            "Chicken Puff",
            "Choco Chip Cookies",
            "Chocolate Truffle Cake",
            "Classic Vanilla Sponge Cake",
            "Oat Raisin Cookies",
            "Whole Wheat Loaf");
    assertThat(counted.getTotalElements()).isEqualTo(6);
    assertThat(inactiveCategory.getContent()).isEmpty();
    assertThat(inactiveCategory.getTotalElements()).isZero();
  }

  private UUID categoryId(String slug) {
    return jdbcTemplate.queryForObject(
        "SELECT id FROM categories WHERE slug = ?", UUID.class, slug);
  }

  private UUID productId(String slug) {
    return jdbcTemplate.queryForObject("SELECT id FROM products WHERE slug = ?", UUID.class, slug);
  }

  private void insertProductWithVariant(String name, String slug) {
    jdbcTemplate.update(
        "INSERT INTO products (category_id, name, slug) VALUES (?, ?, ?)",
        categoryId("breads"),
        name,
        slug);
    jdbcTemplate.update(
        "INSERT INTO product_variants (product_id, name, sku, price) VALUES (?, 'Single', ?, 10.00)",
        productId(slug),
        slug);
  }
}
