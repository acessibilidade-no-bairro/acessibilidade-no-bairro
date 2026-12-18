package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.validation.MaxBytes;
import br.com.acessibilidadenobairro.shared.validation.NoNullCharacter;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 100) @NoNullCharacter String name,
        @NotBlank @Email @Size(max = 254) @NoNullCharacter String email,
        @NotBlank
        @Size(min = 8, message = "Password must have at least 8 characters")
        @MaxBytes(value = 72, message = "Password is too long. Use at most 72 bytes (accented letters count as 2, emoji as 4)")
        String password) {
}
