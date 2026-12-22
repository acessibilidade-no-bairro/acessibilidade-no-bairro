package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.exception.ConflictException;
import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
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
        String email = normalizeEmail(request.email());
        if (repository.findByEmail(email).isPresent()) {
            throw new ConflictException(EMAIL_IN_USE);
        }
        String hash = passwordEncoder.encode(request.password());
        try {
            AppUser user = repository.saveAndFlush(new AppUser(request.name(), email, hash));
            return UserResponse.from(user);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(EMAIL_IN_USE);
        }
    }

    // The only place that decides how an email is written: sign up, sign in and the sign-in limit all use it
    static String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public UserResponse findUser(String email) {
        return repository.findByEmail(email)
                .map(UserResponse::from)
                .orElseThrow(() -> new UsernameNotFoundException("User Not Found"));
    }
}
