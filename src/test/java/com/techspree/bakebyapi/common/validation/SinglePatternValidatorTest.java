package com.techspree.bakebyapi.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.ValueSource;

class SinglePatternValidatorTest {

  // Deliberately unanchored, so the tests prove that the whole value has to match.
  private static final String SORT_REGEXP = "(name|price),(asc|desc)";

  private static ValidatorFactory factory;
  private static Validator validator;

  private record SortParameter(@SinglePattern(regexp = SORT_REGEXP) Object sort) {}

  @BeforeAll
  static void createValidator() {
    factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @AfterAll
  static void closeFactory() {
    factory.close();
  }

  @ParameterizedTest(name = "[{index}] \"{0}\" is valid")
  @ValueSource(strings = {"name,asc", "name,desc", "price,asc", "price,desc"})
  @DisplayName("AC-15: SinglePattern accepts one matching string")
  void acceptsOneMatchingString(String value) {
    // Act
    Set<ConstraintViolation<SortParameter>> violations =
        validator.validate(new SortParameter(value));

    // Assert
    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("AC-15: SinglePattern accepts null")
  void acceptsNull() {
    // Act
    Set<ConstraintViolation<SortParameter>> violations =
        validator.validate(new SortParameter(null));

    // Assert
    assertThat(violations).isEmpty();
  }

  @ParameterizedTest(name = "[{index}] \"{0}\" is invalid")
  @ValueSource(
      strings = {
        "name",
        "price",
        "NAME,ASC",
        "id,asc",
        "name,up",
        "",
        " name,asc",
        "name,asc ",
        "name,asc\n",
        "xname,asc",
        "name,asc,price,asc"
      })
  @DisplayName("AC-15: SinglePattern rejects a string that does not fully match")
  void rejectsNonMatchingString(String value) {
    // Act
    Set<ConstraintViolation<SortParameter>> violations =
        validator.validate(new SortParameter(value));

    // Assert
    assertThat(violations)
        .extracting(violation -> violation.getPropertyPath().toString())
        .containsExactly("sort");
  }

  // Each array is wrapped so JUnit passes it as one argument instead of spreading its elements.
  static final List<Arguments> STRING_ARRAYS =
      List.of(
          Arguments.of((Object) new String[] {"name", "asc"}),
          Arguments.of((Object) new String[] {"name,asc", "price,asc"}),
          Arguments.of((Object) new String[] {"name,asc"}),
          Arguments.of((Object) new String[] {}));

  @ParameterizedTest(name = "[{index}] string array #{index} is invalid")
  @FieldSource("STRING_ARRAYS")
  @DisplayName("AC-15: SinglePattern rejects a string array, as sent by a repeated parameter")
  void rejectsStringArray(Object value) {
    // Act
    Set<ConstraintViolation<SortParameter>> violations =
        validator.validate(new SortParameter(value));

    // Assert
    assertThat(violations)
        .extracting(violation -> violation.getPropertyPath().toString())
        .containsExactly("sort");
  }

  @Test
  @DisplayName("AC-15: SinglePattern's default message does not repeat the rejected value")
  void defaultMessageDoesNotEchoTheValue() {
    // Act
    Set<ConstraintViolation<SortParameter>> violations =
        validator.validate(new SortParameter("<script>"));

    // Assert
    assertThat(violations)
        .extracting(ConstraintViolation::getMessage)
        .containsExactly("must be a single value in the expected format");
  }
}
