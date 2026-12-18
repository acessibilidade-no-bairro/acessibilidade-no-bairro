package br.com.acessibilidadenobairro.assessment;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = VisitDateInRangeValidator.class)
public @interface VisitDateInRange {

    String message() default "Visit date must be between 2000-01-01 and tomorrow";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
