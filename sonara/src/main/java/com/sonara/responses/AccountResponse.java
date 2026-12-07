package com.sonara.responses;
import com.sonara.models.Account;
public record AccountResponse(Long id, String email) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getId(), account.getEmail());
    }
}
