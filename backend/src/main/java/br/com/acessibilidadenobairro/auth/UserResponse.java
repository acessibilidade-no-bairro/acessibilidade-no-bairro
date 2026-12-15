package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.user.AppUser;

// What the API shows about a user. Never the password hash.
public record UserResponse(Long id, String name, String email) {

    static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }
}
