package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.validation.NoNullCharacter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(@NotBlank @Size(max = 254) @NoNullCharacter String email, @NotBlank String password) {
}
