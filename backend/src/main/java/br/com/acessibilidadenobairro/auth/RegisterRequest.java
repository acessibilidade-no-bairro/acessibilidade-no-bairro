package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.validation.MaxBytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Sizes match the app_user columns, so a long value gets a 400 instead of a database error.
// 72 bytes is the most BCrypt can hash: a longer password would fail with a 500.
public record RegisterRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank
        @Size(min = 8, message = "Password must have at least 8 characters")
        @MaxBytes(value = 72, message = "Password is too long. Use at most 72 bytes (accented letters count as 2, emoji as 4)")
        String password) {
}
