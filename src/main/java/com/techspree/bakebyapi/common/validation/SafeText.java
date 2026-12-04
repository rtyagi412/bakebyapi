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
 * Rejects text containing markup ({@code <} or {@code >}) or control characters. {@code null} is
 * valid; combine with {@code @NotBlank} when the value is required.
 */
@Documented
@Constraint(validatedBy = SafeTextValidator.class)
@Target({FIELD, PARAMETER})
@Retention(RUNTIME)
public @interface SafeText {

  String message() default "contains characters that are not allowed";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
