package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.exception.ConflictException;
import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	@Mock
	private AppUserRepository repository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@InjectMocks
	private AuthService authService;

	@Test
	void answersConflictWhenTheUniqueIndexStopsTheInsert() {
		when(repository.findByEmail("maria@example.com")).thenReturn(Optional.empty());
		when(passwordEncoder.encode("segredo123")).thenReturn("hash");
		when(repository.saveAndFlush(any(AppUser.class))).thenThrow(new DataIntegrityViolationException("duplicate key"));

		ConflictException exception = assertThrows(ConflictException.class,
				() -> authService.register(new RegisterRequest("Maria", "maria@example.com", "segredo123")));

		assertEquals(AuthService.EMAIL_IN_USE, exception.getMessage());
	}
}
