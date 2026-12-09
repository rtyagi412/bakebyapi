package com.techspree.bakebyapi.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/** Validates {@link SinglePattern}: one {@code String} that fully matches the expression. */
public class SinglePatternValidator implements ConstraintValidator<SinglePattern, Object> {

  private Pattern pattern;

  @Override
  public void initialize(SinglePattern constraint) {
    pattern = Pattern.compile(constraint.regexp());
  }

  @Override
  public boolean isValid(Object value, ConstraintValidatorContext context) {
    if (value == null) {
      return true;
    }
    return value instanceof String text && pattern.matcher(text).matches();
  }
}
