package br.com.acessibilidadenobairro.shared.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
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
}
