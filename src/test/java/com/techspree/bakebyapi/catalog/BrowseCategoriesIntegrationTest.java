package com.techspree.bakebyapi.catalog;

import static org.assertj.core.api.Assertions.assertThat;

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
class BrowseCategoriesIntegrationTest {

  private static final String LIST = "/api/v1/categories";

  private static final String ONE = "/api/v1/categories/{categoryId}";

  private static final String INSERT_CATEGORY =
      "INSERT INTO categories (name, slug, description, image_url, display_order, is_active)"
          + " VALUES (?, ?, ?, ?, ?, ?)";

  @Autowired private MockMvcTester mvc;

  @Autowired private JdbcTemplate jdbcTemplate;

  private UUID categoryId(String slug) {
    return jdbcTemplate.queryForObject(
        "SELECT id FROM categories WHERE slug = ?", UUID.class, slug);
  }

  @Test
  @DisplayName("AC-1: list and get without Authorization are 200 JSON")
  void publicCallsReturnJson() {
    // Arrange
    UUID cakes = categoryId("cakes");

    // Act
    MvcTestResult list = mvc.get().uri(LIST).exchange();
    MvcTestResult one = mvc.get().uri(ONE, cakes).exchange();

    // Assert
    assertThat(list).hasStatus(HttpStatus.OK);
    assertThat(list).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(list.getMvcResult().getRequest().getHeader(HttpHeaders.AUTHORIZATION)).isNull();
    assertThat(one).hasStatus(HttpStatus.OK);
    assertThat(one).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(one.getMvcResult().getRequest().getHeader(HttpHeaders.AUTHORIZATION)).isNull();
  }

  @Test
  @DisplayName("AC-2: the seeded categories are listed in display order with no page key")
  void listsSeededCategoriesInDisplayOrderWithoutPaging() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].name")
        .asArray()
        .containsExactly("Cakes", "Pastries", "Breads", "Cookies", "Desserts");
    assertThat(result).bodyJson().doesNotHavePath("$.page");
  }

  @Test
  @DisplayName("AC-2: page, size and sort query params are ignored and the list stays whole")
  void pagingAndSortParamsAreIgnored() {
    // Act
    MvcTestResult result = mvc.get().uri(LIST + "?page=1&size=1&sort=name,desc").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].name")
        .asArray()
        .containsExactly("Cakes", "Pastries", "Breads", "Cookies", "Desserts");
    assertThat(result).bodyJson().doesNotHavePath("$.page");
  }

  @Test
  @DisplayName("AC-3: categories sharing a display_order are listed in name order")
  void sameDisplayOrderSortsByName() {
    // Arrange: Breads is seeded with display_order 3
    jdbcTemplate.update(INSERT_CATEGORY, "Zeta Test", "zeta-test", null, null, 3, true);
    jdbcTemplate.update(INSERT_CATEGORY, "Alpha Test", "alpha-test", null, null, 3, true);

    // Act
    MvcTestResult result = mvc.get().uri(LIST).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].name")
        .asArray()
        .containsExactly(
            "Cakes", "Pastries", "Alpha Test", "Breads", "Zeta Test", "Cookies", "Desserts");
  }

  @Test
  @DisplayName("AC-4: an inactive category is absent from the list")
  void inactiveCategoryIsNotListed() {
    // Arrange
    jdbcTemplate.update("UPDATE categories SET is_active = FALSE WHERE slug = ?", "breads");

    // Act
    MvcTestResult result = mvc.get().uri(LIST).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data[*].name")
        .asArray()
        .containsExactly("Cakes", "Pastries", "Cookies", "Desserts");
  }

  @Test
  @DisplayName("AC-5: with no active category the list is 200 with an empty data array")
  void noActiveCategoryGivesEmptyList() {
    // Arrange
    jdbcTemplate.update("UPDATE categories SET is_active = FALSE");

    // Act
    MvcTestResult result = mvc.get().uri(LIST).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().isEmpty();
    assertThat(result).bodyJson().doesNotHavePath("$.page");
  }

  @Test
  @DisplayName("AC-6: cakes fetched by id has its name, slug, description and imageUrl")
  void getsCategoryById() {
    // Arrange
    UUID cakes = categoryId("cakes");

    // Act
    MvcTestResult result = mvc.get().uri(ONE, cakes).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data.id").isEqualTo(cakes.toString());
    assertThat(result).bodyJson().extractingPath("$.data.name").isEqualTo("Cakes");
    assertThat(result).bodyJson().extractingPath("$.data.slug").isEqualTo("cakes");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.description")
        .isEqualTo("Celebration and everyday cakes.");
    assertThat(result).bodyJson().extractingPath("$.data.imageUrl").isEqualTo("1");
    assertThat(result).bodyJson().doesNotHavePath("$.page");
  }

  @Test
  @DisplayName("AC-7: list and get objects have exactly the five keys, null when absent")
  void categoryHasExactlyTheSpecKeys() {
    // Arrange
    jdbcTemplate.update(INSERT_CATEGORY, "Bare Test", "bare-test", null, null, 0, true);
    UUID bare = categoryId("bare-test");

    // Act
    MvcTestResult list = mvc.get().uri(LIST).exchange();
    MvcTestResult one = mvc.get().uri(ONE, bare).exchange();

    // Assert: display_order 0 puts the inserted row first, a seeded row second
    assertThat(list)
        .bodyJson()
        .extractingPath("$.data[0]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnlyKeys("id", "name", "slug", "description", "imageUrl")
        .containsEntry("slug", "bare-test")
        .containsEntry("description", null)
        .containsEntry("imageUrl", null);
    assertThat(list)
        .bodyJson()
        .extractingPath("$.data[1]")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnlyKeys("id", "name", "slug", "description", "imageUrl");
    assertThat(one)
        .bodyJson()
        .extractingPath("$.data")
        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
        .containsOnlyKeys("id", "name", "slug", "description", "imageUrl")
        .containsEntry("description", null)
        .containsEntry("imageUrl", null);
  }

  @Test
  @DisplayName("AC-8: a random UUID is 404 NOT_FOUND with detail \"Category not found\"")
  void unknownCategoryIs404() {
    // Arrange
    UUID unknown = UUID.randomUUID();

    // Act
    MvcTestResult result = mvc.get().uri(ONE, unknown).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Category not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(unknown.toString());
  }

  @Test
  @DisplayName("AC-9: an inactive category is 404 with a body identical to the unknown one")
  void inactiveCategoryIs404LikeUnknown() throws Exception {
    // Arrange
    jdbcTemplate.update("UPDATE categories SET is_active = FALSE WHERE slug = ?", "cakes");
    UUID inactive = categoryId("cakes");
    String unknownBody =
        mvc.get().uri(ONE, UUID.randomUUID()).exchange().getResponse().getContentAsString();

    // Act
    MvcTestResult result = mvc.get().uri(ONE, inactive).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).bodyJson().isStrictlyEqualTo(unknownBody);
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Category not found");
  }

  @ParameterizedTest(name = "[{index}] categoryId {0} is rejected")
  @CsvSource({"abc,abc", "123,123", "%3Cscript%3E,script"})
  @DisplayName("AC-11: a categoryId that is not a UUID is 400 VALIDATION_FAILED, value not echoed")
  void badCategoryIdIs400(String rawPathSegment, String echoFragment) {
    // Act
    MvcTestResult result = mvc.get().uri(URI.create(LIST + "/" + rawPathSegment)).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("categoryId");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be a valid UUID");
    assertThat(result).bodyText().doesNotContain(echoFragment).doesNotContain("<");
  }
}
