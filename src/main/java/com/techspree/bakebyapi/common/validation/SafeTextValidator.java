package com.techspree.bakebyapi.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Validates {@link SafeText}: no {@code <}, no {@code >} and no ISO control characters. */
public class SafeTextValidator implements ConstraintValidator<SafeText, CharSequence> {

  @Override
  public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
    if (value == null) {
      return true;
    }
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      if (c == '<' || c == '>' || Character.isISOControl(c)) {
        return false;
      }
    }
    return true;
  }
}
