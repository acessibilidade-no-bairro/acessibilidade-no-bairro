package br.com.acessibilidadenobairro.assessment;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;

public class VisitDateInRangeValidator implements ConstraintValidator<VisitDateInRange, LocalDate> {

    private static final LocalDate OLDEST = LocalDate.of(2000, 1, 1);

    @Override
    public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
        return value == null || (!value.isBefore(OLDEST) && !value.isAfter(LocalDate.now().plusDays(1)));
    }
}
