package com.sonara.controllers;

import com.sonara.requests.*;
import com.sonara.responses.AccountResponse;
import com.sonara.services.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AccountController {
    private final AccountService service;
    public AccountController(AccountService service) { this.service = service; }
    public record CsrfResponse(String token, String headerName, String parameterName) { }
    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName(), token.getParameterName());
    }
    @PostMapping("/register")
    public ResponseEntity<AccountResponse> register(@Valid @RequestBody RegistrationRequest request) {
        return ResponseEntity.status(201).body(service.register(request));
    }
    @GetMapping("/me")
    public AccountResponse me() { return service.me(); }
    @DeleteMapping("/me")
    public ResponseEntity<Void> delete(@Valid @RequestBody DeleteAccountRequest details, Authentication authentication,
                                      HttpServletRequest request, HttpServletResponse response) {
        service.delete(details.password());
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        return ResponseEntity.noContent().build();
    }
}
