package com.techspree.bakebyapi.common.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * Requires a single string that fully matches {@link #regexp()}. Anything else, such as the {@code
 * String[]} of a repeated request parameter, is invalid. {@code null} is valid; combine with
 * {@code @NotNull} when the value is required.
 *
 * <p>Declare the annotated element as {@code Object}: a {@code String} request parameter sent twice
 * is joined with a comma before validation.
 */
@Documented
@Constraint(validatedBy = SinglePatternValidator.class)
@Target({FIELD, PARAMETER})
@Retention(RUNTIME)
public @interface SinglePattern {

  /** The regular expression the whole value must match. */
  String regexp();

  String message() default "must be a single value in the expected format";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
