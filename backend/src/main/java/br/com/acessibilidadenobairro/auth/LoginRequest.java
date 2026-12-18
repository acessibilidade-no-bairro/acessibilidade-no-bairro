package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.validation.NoNullCharacter;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank @NoNullCharacter String email, @NotBlank String password) {
}
