package com.techspree.bakebyapi.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.TestcontainersConfiguration;
import jakarta.persistence.EntityManagerFactory;
import java.net.URI;
import java.util.UUID;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class BrowseProductsIntegrationTest {

  private static final String LIST = "/api/v1/products";

  private static final String NAMES = "$.data[*].name";

  private static final String[] BY_NAME = {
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

  private static final String[] BY_NAME_DESC = {
    "Whole Wheat Loaf",
    "Walnut Brownie",
    "Oat Raisin Cookies",
    "Mango Mousse Cup",
    "Garlic Bread",
    "Classic Vanilla Sponge Cake",
    "Chocolate Truffle Cake",
    "Choco Chip Cookies",
    "Chicken Puff",
    "Butter Croissant"
  };

  /** Seeded order by from-price ascending: 60, 70, 90, 110, 120, 130, 170, 180, 400, 550. */
  private static final String[] BY_PRICE = {
    "Whole Wheat Loaf",
    "Chicken Puff",
    "Butter Croissant",
    "Walnut Brownie",
    "Garlic Bread",
    "Mango Mousse Cup",
    "Oat Raisin Cookies",
    "Choco Chip Cookies",
    "Classic Vanilla Sponge Cake",
    "Chocolate Truffle Cake"
  };

  @Autowired private MockMvcTester mvc;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private EntityManagerFactory entityManagerFactory;

  private UUID categoryId(String slug) {
    return jdbcTemplate.queryForObject(
        "SELECT id FROM categories WHERE slug = ?", UUID.class, slug);
  }

  private static String[] reversed(String[] values) {
    String[] copy = new String[values.length];
    for (int i = 0; i < values.length; i++) {
      copy[i] = values[values.length - 1 - i];
    }
    return copy;
  }

  private void assertNames(MvcTestResult result, String... names) {
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath(NAMES).asArray().containsExactly((Object[]) names);
  }

  @Test
  @DisplayName("AC-2: the seeded products are listed by name with page 0, size 20, total 10")
  void listsSeededProductsByNameWithPageInfo() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).exchange();

    // Assert
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertNames(result, BY_NAME);
    assertThat(result).bodyJson().extractingPath("$.page.number").isEqualTo(0);
    assertThat(result).bodyJson().extractingPath("$.page.size").isEqualTo(20);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(10);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(1);
  }

  @Test
  @DisplayName("AC-3: each item has exactly the spec keys, nested category, and fromPrice 550.00")
  void listItemHasExactlyTheSpecKeys() {
    // Arrange
    jdbcTemplate.update(
        "UPDATE products SET description = NULL, image_url = NULL WHERE slug = ?", "garlic-bread");

    // Act
    MvcTestResult result = mvc.get().uri(LIST).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data")
        .asInstanceOf(InstanceOfAssertFactories.list(Object.class))
        .hasSize(10)
        .allSatisfy(item ->
            assertThat(item)
                .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
                .containsOnlyKeys(
                    "id",
                    "name",
                    "slug",
                    "description",
                    "imageUrl",
                    "vegetarian",
                    "category",
                    "fromPrice")
                .extractingByKey("category")
                .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
                .containsOnlyKeys("id", "name", "slug"));
    // Chocolate Truffle Cake is index 3 in name order
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[3].slug")
        .isEqualTo("chocolate-truffle-cake");
    assertThat(result).bodyJson().extractingPath("$.data[3].fromPrice").isEqualTo(550.00);
    assertThat(result).bodyJson().extractingPath("$.data[3].vegetarian").isEqualTo(true);
    assertThat(result).bodyJson().extractingPath("$.data[3].imageUrl").isEqualTo("101");
    assertThat(result).bodyJson().extractingPath("$.data[3].category.slug").isEqualTo("cakes");
    assertThat(result).bodyJson().extractingPath("$.data[3].category.name").isEqualTo("Cakes");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[3].category.id")
        .isEqualTo(categoryId("cakes").toString());
    // Garlic Bread keeps its null keys
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[5]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsEntry("description", null)
        .containsEntry("imageUrl", null);
    assertThat(result).bodyText().doesNotContain("sku").doesNotContain("active");
  }

  @Test
  @DisplayName("AC-4: categoryId of cakes returns the two cakes; a random UUID returns []")
  void filtersByCategory() {
    // Act
    MvcTestResult cakes =
        mvc.get().uri(LIST).queryParam("categoryId", categoryId("cakes").toString()).exchange();
    MvcTestResult unknown =
        mvc.get().uri(LIST).queryParam("categoryId", UUID.randomUUID().toString()).exchange();

    // Assert
    assertNames(cakes, "Chocolate Truffle Cake", "Classic Vanilla Sponge Cake");
    assertThat(cakes).bodyJson().extractingPath("$.page.totalElements").isEqualTo(2);
    assertThat(unknown).hasStatus(HttpStatus.OK);
    assertThat(unknown).bodyJson().extractingPath("$.data").asArray().isEmpty();
  }

  @Test
  @DisplayName("AC-5: vegetarian=false gives the three non-vegetarian products, true the other 7")
  void filtersByVegetarian() {
    // Act
    MvcTestResult nonVeg = mvc.get().uri(LIST + "?vegetarian=false").exchange();
    MvcTestResult veg = mvc.get().uri(LIST + "?vegetarian=true").exchange();

    // Assert
    assertNames(nonVeg, "Chicken Puff", "Classic Vanilla Sponge Cake", "Walnut Brownie");
    assertNames(
        veg,
        "Butter Croissant",
        "Choco Chip Cookies",
        "Chocolate Truffle Cake",
        "Garlic Bread",
        "Mango Mousse Cup",
        "Oat Raisin Cookies",
        "Whole Wheat Loaf");
  }

  @Test
  @DisplayName("AC-6: search is case-insensitive, partial and stripped")
  void searchIsCaseInsensitiveAndStripped() {
    // Act
    MvcTestResult plain = mvc.get().uri(LIST + "?search=CHOC").exchange();
    MvcTestResult padded = mvc.get().uri(LIST).queryParam("search", " choc ").exchange();

    // Assert
    assertNames(plain, "Choco Chip Cookies", "Chocolate Truffle Cake");
    assertNames(padded, "Choco Chip Cookies", "Chocolate Truffle Cake");
  }

  @Test
  @DisplayName("AC-7: a term found only in a description does not match")
  void searchIgnoresDescription() {
    // Arrange
    jdbcTemplate.update(
        "UPDATE products SET description = 'zqxuniqueword inside' WHERE slug = ?", "garlic-bread");

    // Act
    MvcTestResult byDescription = mvc.get().uri(LIST + "?search=zqxuniqueword").exchange();
    MvcTestResult byName = mvc.get().uri(LIST + "?search=garlic").exchange();

    // Assert
    assertThat(byDescription).hasStatus(HttpStatus.OK);
    assertThat(byDescription).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertNames(byName, "Garlic Bread");
  }

  @ParameterizedTest(name = "[{index}] search \"{0}\" matches nothing")
  @ValueSource(strings = {"%", "_", "\\"})
  @DisplayName("AC-8: wildcard characters match literally")
  void wildcardsMatchLiterally(String search) {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).queryParam("search", search).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(0);
  }

  @Test
  @DisplayName("AC-8: an all-spaces search is ignored and all 10 products are returned")
  void blankSearchIsIgnored() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).queryParam("search", "   ").exchange();

    // Assert
    assertNames(result, BY_NAME);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(10);
  }

  @Test
  @DisplayName("AC-9: categoryId, vegetarian and search combine with AND")
  void filtersCombine() {
    // Act
    MvcTestResult result =
        mvc.get()
            .uri(LIST)
            .queryParam("categoryId", categoryId("cakes").toString())
            .queryParam("vegetarian", "true")
            .queryParam("search", "cake")
            .exchange();

    // Assert
    assertNames(result, "Chocolate Truffle Cake");
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(1);
  }

  @Test
  @DisplayName("AC-10: sort=name,desc is the reverse of the default order")
  void sortsByNameDescending() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST + "?sort=name,desc").exchange();

    // Assert
    assertNames(result, BY_NAME_DESC);
  }

  @Test
  @DisplayName("AC-11: sort=price,asc and price,desc order by from-price")
  void sortsByFromPriceBothWays() {
    // Act
    MvcTestResult asc = mvc.get().uri(LIST + "?sort=price,asc").exchange();
    MvcTestResult desc = mvc.get().uri(LIST + "?sort=price,desc").exchange();

    // Assert
    assertNames(asc, BY_PRICE);
    assertThat(asc)
        .bodyJson()
        .extractingPath("$.data[*].fromPrice")
        .asArray()
        .containsExactly(
            60.00, 70.00, 90.00, 110.00, 120.00, 130.00, 170.00, 180.00, 400.00, 550.00);
    assertNames(desc, reversed(BY_PRICE));
    assertThat(desc)
        .bodyJson()
        .extractingPath("$.data[*].fromPrice")
        .asArray()
        .containsExactly(
            550.00, 400.00, 180.00, 170.00, 130.00, 120.00, 110.00, 90.00, 70.00, 60.00);
  }

  @Test
  @DisplayName("AC-12: two products with the same from-price sort by name in both directions")
  void samePriceSortsByName() {
    // Arrange: Garlic Bread's cheapest variant (120) is set to 110, like Walnut Brownie
    jdbcTemplate.update(
        "UPDATE product_variants SET price = 110.00 WHERE sku = 'bread-garlic-200g'");

    // Act
    MvcTestResult asc = mvc.get().uri(LIST + "?sort=price,asc").exchange();
    MvcTestResult desc = mvc.get().uri(LIST + "?sort=price,desc").exchange();

    // Assert
    assertNames(
        asc,
        "Whole Wheat Loaf",
        "Chicken Puff",
        "Butter Croissant",
        "Garlic Bread",
        "Walnut Brownie",
        "Mango Mousse Cup",
        "Oat Raisin Cookies",
        "Choco Chip Cookies",
        "Classic Vanilla Sponge Cake",
        "Chocolate Truffle Cake");
    assertNames(
        desc,
        "Chocolate Truffle Cake",
        "Classic Vanilla Sponge Cake",
        "Choco Chip Cookies",
        "Oat Raisin Cookies",
        "Mango Mousse Cup",
        "Garlic Bread",
        "Walnut Brownie",
        "Butter Croissant",
        "Chicken Puff",
        "Whole Wheat Loaf");
  }

  @Test
  @DisplayName("AC-13: size=3 page=1 by price is the 4th to 6th cheapest; page=9 is empty")
  void pagesTheResults() {
    // Act
    MvcTestResult second = mvc.get().uri(LIST + "?size=3&page=1&sort=price,asc").exchange();
    MvcTestResult past = mvc.get().uri(LIST + "?size=3&page=9&sort=price,asc").exchange();

    // Assert
    assertNames(second, "Walnut Brownie", "Garlic Bread", "Mango Mousse Cup");
    assertThat(second).bodyJson().extractingPath("$.page.number").isEqualTo(1);
    assertThat(second).bodyJson().extractingPath("$.page.size").isEqualTo(3);
    assertThat(second).bodyJson().extractingPath("$.page.totalElements").isEqualTo(10);
    assertThat(second).bodyJson().extractingPath("$.page.totalPages").isEqualTo(4);
    assertThat(past).hasStatus(HttpStatus.OK);
    assertThat(past).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertThat(past).bodyJson().extractingPath("$.page.totalElements").isEqualTo(10);
    assertThat(past).bodyJson().extractingPath("$.page.totalPages").isEqualTo(4);
  }

  @ParameterizedTest(name = "[{index}] {0}={1} is rejected")
  @CsvSource({
    "size,0",
    "size,101",
    "size,abc",
    "page,-1",
    "page,21474837",
    "page,abc",
  })
  @DisplayName("AC-14: a bad page or size is 400 VALIDATION_FAILED naming the parameter")
  void badPageOrSizeIs400(String name, String value) {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).queryParam(name, value).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray().contains(name);
    assertThat(result).bodyText().doesNotContain("\"" + value + "\"");
  }

  @Test
  @DisplayName("AC-14: size=100 is accepted")
  void maximumSizeIsAccepted() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST + "?size=100").exchange();

    // Assert
    assertNames(result, BY_NAME);
    assertThat(result).bodyJson().extractingPath("$.page.size").isEqualTo(100);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(1);
  }

  @ParameterizedTest(name = "[{index}] sort={0} is rejected")
  @ValueSource(strings = {"name", "price", "NAME,ASC", "id,asc", "name,up"})
  @DisplayName("AC-15: a sort outside the four allowed values is 400 on field sort")
  void badSortIs400(String sort) {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).queryParam("sort", sort).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray().contains("sort");
  }

  @ParameterizedTest(name = "[{index}] repeated sort {0} and {1} is rejected")
  @CsvSource(
      delimiter = ';',
      value = {"name,asc;price,asc", "name,asc;name,asc"})
  @DisplayName("AC-15: a sort parameter sent twice is 400 on field sort")
  void repeatedSortIs400(String first, String second) {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).queryParam("sort", first, second).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray().contains("sort");
  }

  @Test
  @DisplayName("AC-15: sort=name&sort=asc (joins to name,asc) is 400 on field sort")
  void splitSortIs400() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST + "?sort=name&sort=asc").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray().contains("sort");
  }

  @ParameterizedTest(name = "[{index}] {0}={1} is rejected")
  @CsvSource({"categoryId,abc", "vegetarian,maybe", "search,<script>"})
  @DisplayName("AC-16: a bad filter is 400 naming the parameter, value not echoed")
  void badFilterInputIs400WithoutEcho(String name, String value) {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).queryParam(name, value).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray().contains(name);
    assertThat(result).bodyText().doesNotContain(value);
  }

  @Test
  @DisplayName("AC-16: a search of 151 characters is 400 on field search, value not echoed")
  void tooLongSearchIs400WithoutEcho() {
    // Arrange
    String tooLong = "a".repeat(151);

    // Act
    MvcTestResult result = mvc.get().uri(LIST).queryParam("search", tooLong).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray().contains("search");
    assertThat(result).bodyText().doesNotContain(tooLong);
  }

  @Test
  @DisplayName("AC-16: a search of 150 characters is accepted")
  void longestSearchIsAccepted() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).queryParam("search", "a".repeat(150)).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().isEmpty();
  }

  @Test
  @DisplayName("AC-17: filters that match nothing give 200, empty data and total 0")
  void noMatchGivesEmptyPage() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST + "?vegetarian=false&search=croissant").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(0);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(0);
  }

  @Test
  @DisplayName("AC-21: inactive product, inactive category and variant-less product are hidden")
  void hiddenProductsAreNotListedOrCounted() {
    // Arrange: inactive product, product in inactive category, product with no active variant
    jdbcTemplate.update("UPDATE products SET is_active = FALSE WHERE slug = ?", "garlic-bread");
    jdbcTemplate.update("UPDATE categories SET is_active = FALSE WHERE slug = ?", "pastries");
    jdbcTemplate.update(
        "UPDATE product_variants SET is_active = FALSE WHERE product_id ="
            + " (SELECT id FROM products WHERE slug = ?)",
        "walnut-brownie");

    // Act
    MvcTestResult result = mvc.get().uri(LIST).exchange();

    // Assert: Garlic Bread, Butter Croissant, Chicken Puff and Walnut Brownie are gone
    assertNames(
        result,
        "Choco Chip Cookies",
        "Chocolate Truffle Cake",
        "Classic Vanilla Sponge Cake",
        "Mango Mousse Cup",
        "Oat Raisin Cookies",
        "Whole Wheat Loaf");
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(6);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(1);
  }

  @Test
  @DisplayName("AC-25: size=1 and size=5 run the same number of SQL statements")
  void statementCountDoesNotGrowWithPageSize() {
    // Arrange
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    mvc.get().uri(LIST + "?size=1").exchange();

    // Act
    statistics.clear();
    MvcTestResult one = mvc.get().uri(LIST + "?size=1").exchange();
    long statementsForOne = statistics.getPrepareStatementCount();
    statistics.clear();
    MvcTestResult five = mvc.get().uri(LIST + "?size=5").exchange();
    long statementsForFive = statistics.getPrepareStatementCount();

    // Assert
    assertThat(one).bodyJson().extractingPath("$.data").asArray().hasSize(1);
    assertThat(five).bodyJson().extractingPath("$.data").asArray().hasSize(5);
    assertThat(statementsForOne).isPositive();
    assertThat(statementsForFive).isEqualTo(statementsForOne);
  }

  private UUID productId(String slug) {
    return jdbcTemplate.queryForObject("SELECT id FROM products WHERE slug = ?", UUID.class, slug);
  }

  @Test
  @DisplayName("AC-1: list and detail without an Authorization header are 200 application/json")
  void publicCallsReturnJson() {
    // Act
    MvcTestResult list = mvc.get().uri(LIST).exchange();
    MvcTestResult detail = mvc.get().uri(LIST + "/" + productId("walnut-brownie")).exchange();

    // Assert
    assertThat(list).hasStatus(HttpStatus.OK);
    assertThat(list).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(detail).hasStatus(HttpStatus.OK);
    assertThat(detail).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
  }

  @Test
  @DisplayName("AC-18: an inactive cheapest variant is ignored in list fromPrice, sort and detail")
  void inactiveVariantNeverCounts() {
    // Arrange: Whole Wheat Loaf loses its 60.00 variant; its cheapest active one is 110.00
    jdbcTemplate.update(
        "UPDATE product_variants SET is_active = FALSE WHERE sku = ?", "bread-whole-wheat-400g");

    // Act
    MvcTestResult list = mvc.get().uri(LIST + "?sort=price,asc").exchange();
    MvcTestResult detail = mvc.get().uri(LIST + "/" + productId("whole-wheat-loaf")).exchange();

    // Assert: ties at 110.00 (Walnut Brownie, Whole Wheat Loaf) fall back to name
    assertNames(
        list,
        "Chicken Puff",
        "Butter Croissant",
        "Walnut Brownie",
        "Whole Wheat Loaf",
        "Garlic Bread",
        "Mango Mousse Cup",
        "Oat Raisin Cookies",
        "Choco Chip Cookies",
        "Classic Vanilla Sponge Cake",
        "Chocolate Truffle Cake");
    assertThat(list).bodyJson().extractingPath("$.data[3].fromPrice").isEqualTo(110.00);
    assertThat(detail).hasStatus(HttpStatus.OK);
    assertThat(detail).bodyJson().extractingPath("$.data.fromPrice").isEqualTo(110.00);
    assertThat(detail)
        .bodyJson()
        .extractingPath("$.data.variants[*].name")
        .asArray()
        .containsExactly("800 g", "1.2 kg");
    assertThat(detail)
        .bodyJson()
        .extractingPath("$.data.variants[*].price")
        .asArray()
        .containsExactly(110.00, 160.00);
  }

  @Test
  @DisplayName("AC-19: Walnut Brownie has 3 variants, 5 allergens in order, exact keys, no sku")
  void getsProductWithVariantsAndAllergens() {
    // Arrange
    UUID id = productId("walnut-brownie");

    // Act
    MvcTestResult result = mvc.get().uri(LIST + "/" + id).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnlyKeys(
            "id",
            "name",
            "slug",
            "description",
            "imageUrl",
            "vegetarian",
            "category",
            "fromPrice",
            "variants",
            "allergens");
    assertThat(result).bodyJson().extractingPath("$.data.id").isEqualTo(id.toString());
    assertThat(result).bodyJson().extractingPath("$.data.name").isEqualTo("Walnut Brownie");
    assertThat(result).bodyJson().extractingPath("$.data.slug").isEqualTo("walnut-brownie");
    assertThat(result).bodyJson().extractingPath("$.data.vegetarian").isEqualTo(false);
    assertThat(result).bodyJson().extractingPath("$.data.fromPrice").isEqualTo(110.00);
    assertThat(result).bodyJson().extractingPath("$.data.category.slug").isEqualTo("desserts");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.variants[*].name")
        .asArray()
        .containsExactly("Single", "Box of 6", "Box of 12");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.variants[*].price")
        .asArray()
        .containsExactly(110.00, 600.00, 1140.00);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.variants")
        .asInstanceOf(InstanceOfAssertFactories.list(Object.class))
        .allSatisfy(variant ->
            assertThat(variant)
                .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
                .containsOnlyKeys("id", "name", "price"));
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.allergens[*].name")
        .asArray()
        .containsExactly("Eggs", "Gluten", "Milk", "Soy", "Tree Nuts");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.allergens")
        .asInstanceOf(InstanceOfAssertFactories.list(Object.class))
        .allSatisfy(allergen ->
            assertThat(allergen)
                .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
                .containsOnlyKeys("id", "name", "description"));
    assertThat(result).bodyText().doesNotContain("sku").doesNotContain("dessert-walnut-brownie");
  }

  @Test
  @DisplayName("AC-20: a visible product with no allergen rows has allergens []")
  void productWithoutAllergensHasEmptyList() {
    // Arrange
    jdbcTemplate.update(
        "DELETE FROM product_allergens WHERE product_id = ?", productId("garlic-bread"));

    // Act
    MvcTestResult result = mvc.get().uri(LIST + "/" + productId("garlic-bread")).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data.allergens").asArray().isEmpty();
    assertThat(result).bodyJson().extractingPath("$.data.variants").asArray().hasSize(3);
  }

  @ParameterizedTest(name = "[{index}] {0} product is 404 like an unknown id")
  @ValueSource(strings = {"inactive", "inactive-category", "no-active-variant"})
  @DisplayName("AC-22: a hidden product is 404 NOT_FOUND, identical to a random UUID")
  void hiddenProductIs404LikeUnknown(String kind) {
    // Arrange
    UUID id = productId("garlic-bread");
    switch (kind) {
      case "inactive" ->
          jdbcTemplate.update("UPDATE products SET is_active = FALSE WHERE id = ?", id);
      case "inactive-category" ->
          jdbcTemplate.update(
              "UPDATE categories SET is_active = FALSE WHERE id ="
                  + " (SELECT category_id FROM products WHERE id = ?)",
              id);
      default ->
          jdbcTemplate.update(
              "UPDATE product_variants SET is_active = FALSE WHERE product_id = ?", id);
    }

    // Act
    MvcTestResult hidden = mvc.get().uri(LIST + "/" + id).exchange();
    MvcTestResult unknown = mvc.get().uri(LIST + "/" + UUID.randomUUID()).exchange();

    // Assert
    assertThat(hidden).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(hidden).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(hidden).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(hidden).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(hidden).bodyJson().extractingPath("$.detail").isEqualTo("Product not found");
    assertThat(unknown).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(unknown).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(unknown).bodyJson().extractingPath("$.detail").isEqualTo("Product not found");
    assertThat(hidden).bodyText().doesNotContain(id.toString());
  }

  @ParameterizedTest(name = "[{index}] productId {0} is rejected")
  @ValueSource(strings = {"abc", "123", "%3Cscript%3E"})
  @DisplayName("AC-23: a non-UUID productId is 400 VALIDATION_FAILED on productId, not echoed")
  void badProductIdIs400(String value) {
    // Act
    MvcTestResult result = mvc.get().uri(URI.create(LIST + "/" + value)).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("productId");
    assertThat(result).bodyText().doesNotContain(value).doesNotContain("<script>");
  }
}
