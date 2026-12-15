package br.com.acessibilidadenobairro.shared.validation;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaxBytesValidatorTest {

    private record Sample(@MaxBytes(72) String value) {
    }

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void acceptsNull() {
        assertTrue(validator.validate(new Sample(null)).isEmpty());
    }

    @Test
    void acceptsExactly72Bytes() {
        assertTrue(validator.validate(new Sample("a".repeat(72))).isEmpty());
    }

    @Test
    void rejects73Bytes() {
        assertEquals(1, validator.validate(new Sample("a".repeat(73))).size());
    }

    // 37 characters, but "ç" takes 2 bytes in UTF-8: 74 bytes.
    @Test
    void countsBytesNotCharacters() {
        assertEquals(1, validator.validate(new Sample("ç".repeat(37))).size());
    }
}
