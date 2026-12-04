package com.techspree.bakebyapi.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class SafeTextValidatorTest {

  private final SafeTextValidator validator = new SafeTextValidator();

  @ParameterizedTest(name = "[{index}] \"{0}\" is valid")
  @NullSource
  @ValueSource(strings = {"Bakeby", "", "Bakeby Sector 16, Faridabad", "Café & Bakes - 121007"})
  @DisplayName("SafeText accepts null and plain text")
  void acceptsNullAndPlainText(String value) {
    // Act
    boolean valid = validator.isValid(value, null);

    // Assert
    assertThat(valid).isTrue();
  }

  @ParameterizedTest(name = "[{index}] invalid input #{index}")
  @ValueSource(strings = {"<script>", "a>b", "a<b", "a\u0000b", "a\u001Fb", "a\nb", "a\u007Fb"})
  @DisplayName("SafeText rejects markup and control characters")
  void rejectsMarkupAndControlCharacters(String value) {
    // Act
    boolean valid = validator.isValid(value, null);

    // Assert
    assertThat(valid).isFalse();
  }
}
