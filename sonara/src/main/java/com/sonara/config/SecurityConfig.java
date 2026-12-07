package com.sonara.config;

import com.sonara.exceptions.ApiError;
import com.sonara.models.AccountRepository;
import com.sonara.responses.AccountResponse;
import com.sonara.security.CurrentAccount;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        var bcrypt = new BCryptPasswordEncoder(12);
        return new PasswordEncoder() {
            @Override public String encode(CharSequence raw) { return bcrypt.encode(raw); }
            @Override public boolean matches(CharSequence raw, String encoded) {
                return raw != null && raw.toString().getBytes(StandardCharsets.UTF_8).length <= 72
                        && bcrypt.matches(raw, encoded);
            }
        };
    }
    @Bean
    UserDetailsService accountDetails(AccountRepository accounts) {
        return email -> accounts.findByEmail(email.strip().toLowerCase(Locale.ROOT))
                // Immutable ID in the session prevents an old session reviving after email reuse.
                .map(account -> User.withUsername(account.getId().toString()).password(account.getPasswordHash()).roles("USER").build())
                .orElseThrow(() -> new UsernameNotFoundException("Invalid email or password"));
    }
    @Bean
    SecurityFilterChain security(HttpSecurity http, JsonMapper json, CurrentAccount current) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/styles.css", "/app.js", "/api/auth/csrf", "/covers/**").permitAll()
                        .requestMatchers("/api/auth/register", "/api/auth/login", "/error").permitAll()
                        .requestMatchers("/api/**").authenticated().anyRequest().denyAll())
                // Keep session-backed CSRF for registration/login and every private write.
                .csrf(csrf -> { })
                .requestCache(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((req, res, ex) -> write(res, json, 401, new ApiError(401, "Sign in to continue", Map.of())))
                        .accessDeniedHandler((req, res, ex) -> write(res, json, 403, new ApiError(403, "Request denied; check the CSRF token", Map.of()))))
                .formLogin(form -> form.loginPage("/api/auth/login").loginProcessingUrl("/api/auth/login")
                        .usernameParameter("email").passwordParameter("password")
                        .successHandler((req, res, auth) -> write(res, json, 200, AccountResponse.from(current.account())))
                        .failureHandler((req, res, ex) -> write(res, json, 401, new ApiError(401, "Invalid email or password", Map.of()))))
                .logout(logout -> logout.logoutUrl("/api/auth/logout").invalidateHttpSession(true)
                        .clearAuthentication(true).deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((req, res, auth) -> res.setStatus(204)));
        return http.build();
    }
    private static void write(HttpServletResponse response, JsonMapper json, int status, Object body) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json.writeValueAsString(body));
    }
}
