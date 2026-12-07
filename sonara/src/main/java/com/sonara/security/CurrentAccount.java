package com.sonara.security;

import com.sonara.exceptions.AccountException;
import com.sonara.models.Account;
import com.sonara.models.AccountRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Resolve an immutable authenticated account ID for every private operation. */
@Component
public class CurrentAccount {
    private final AccountRepository accounts;
    public CurrentAccount(AccountRepository accounts) { this.accounts = accounts; }
    public Account account() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) throw unauthorized();
        try {
            return accounts.findById(Long.parseLong(auth.getName())).orElseThrow(this::unauthorized);
        } catch (NumberFormatException exception) {
            throw unauthorized();
        }
    }
    public Long id() { return account().getId(); }
    private AccountException unauthorized() {
        SecurityContextHolder.clearContext();
        return new AccountException(401, "Sign in to continue");
    }
}
