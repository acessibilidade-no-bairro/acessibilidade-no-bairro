package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.exception.ConflictException;
import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    static final String EMAIL_IN_USE = "This email is already in use";

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        // Locale.ROOT: on a Turkish machine, "I".toLowerCase() would give a dotless ı.
        String email = request.email().toLowerCase(Locale.ROOT);
        if (repository.findByEmail(email).isPresent()) {
            throw new ConflictException(EMAIL_IN_USE);
        }
        String hash = passwordEncoder.encode(request.password());
        try {
            // saveAndFlush runs the INSERT here, so a unique index violation lands in this catch.
            AppUser user = repository.saveAndFlush(new AppUser(request.name(), email, hash));
            return UserResponse.from(user);
        } catch (DataIntegrityViolationException e) {
            // Two sign ups with the same email at the same time: the database index stops the second one.
            throw new ConflictException(EMAIL_IN_USE);
        }
    }

    @Transactional(readOnly = true)
    public UserResponse findUser(String email) {
        return repository.findByEmail(email)
                .map(UserResponse::from)
                .orElseThrow();
    }
}
