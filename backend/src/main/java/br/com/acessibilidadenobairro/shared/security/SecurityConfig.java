package br.com.acessibilidadenobairro.shared.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain (HttpSecurity httpSecurity, ProblemDetailAuthenticationEntryPoint problemDetailAuthenticationEntryPoint, ProblemDetailAccessDeniedHandler problemDetailAccessDeniedHandler){
        return httpSecurity.authorizeHttpRequests(authorizeConfig -> {
            authorizeConfig.requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
            authorizeConfig.requestMatchers("/error").permitAll();
            authorizeConfig.requestMatchers(HttpMethod.GET, "/api/places", "/api/places/*").permitAll();
            authorizeConfig.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll();
            authorizeConfig.anyRequest().authenticated();
        }).exceptionHandling(exceptionConfig -> {
            exceptionConfig.authenticationEntryPoint(problemDetailAuthenticationEntryPoint);

            exceptionConfig.accessDeniedHandler(problemDetailAccessDeniedHandler);
        }).csrf(csrf -> csrf.spa()).build();
    }

    // BCrypt on purpose, not DelegatingPasswordEncoder: the 72-byte password limit is a BCrypt rule,
    // so keeping the algorithm explicit keeps that rule easy to follow.
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Used by the sign in controller. DaoAuthenticationProvider compares the password with the hash and,
    // when the email does not exist, still hashes a fake password, so timing does not reveal which emails exist.
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
