package br.com.acessibilidadenobairro.auth;

import jakarta.validation.constraints.NotBlank;

// No @Email or size rules on purpose: any wrong sign in gets the same 401,
// so the answer gives no hints to someone guessing accounts.
public record LoginRequest(@NotBlank String email, @NotBlank String password) {
}
