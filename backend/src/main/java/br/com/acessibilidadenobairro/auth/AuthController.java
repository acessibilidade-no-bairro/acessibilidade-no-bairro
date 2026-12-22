package br.com.acessibilidadenobairro.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final AuthService authService;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final AuthenticationManager authenticationManager;
    private final CsrfTokenRepository csrfTokenRepository;

    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();
    private final SecurityContextHolderStrategy securityContextHolderStrategy = SecurityContextHolder.getContextHolderStrategy();

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest body) {
        return authService.register(body);
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest body,
                              HttpServletRequest request, HttpServletResponse response) {
        String email = AuthService.normalizeEmail(body.email());
        String ip = request.getRemoteAddr();
        loginAttemptLimiter.reserve(email, ip);

        Authentication authentication;
        try {
            if (body.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
                throw new BadCredentialsException("Password longer than BCrypt reads");
            }

            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, body.password()));
        } catch (BadCredentialsException e) {
            loginAttemptLimiter.recordFailure(email, ip);
            throw e;
        } catch (RuntimeException | Error e) {
            loginAttemptLimiter.release(email, ip);
            throw e;
        }
        loginAttemptLimiter.recordSuccess(email, ip);

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        renewCsrfToken(authentication, request, response);

        return authService.findUser(authentication.getName());
    }

    private void renewCsrfToken(Authentication authentication,
                                HttpServletRequest request, HttpServletResponse response) {
        new CsrfAuthenticationStrategy(csrfTokenRepository).onAuthentication(authentication, request, response);
        ((CsrfToken) request.getAttribute(CsrfToken.class.getName())).getToken();
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication){

        return authService.findUser(authentication.getName());

    }

}
