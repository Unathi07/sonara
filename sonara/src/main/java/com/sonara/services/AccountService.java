package com.sonara.services;

import com.sonara.exceptions.AccountException;
import com.sonara.models.*;
import com.sonara.requests.RegistrationRequest;
import com.sonara.responses.AccountResponse;
import com.sonara.security.CurrentAccount;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AccountService {
    private final AccountRepository accounts;
    private final PasswordEncoder passwords;
    private final CurrentAccount current;
    private final PlaylistSongRepository memberships;
    private final PlaylistRepository playlists;
    private final SongRepository songs;
    private final JournalEntryRepository entries;
    public AccountService(AccountRepository accounts, PasswordEncoder passwords, CurrentAccount current,
                          PlaylistSongRepository memberships, PlaylistRepository playlists, SongRepository songs, JournalEntryRepository entries) {
        this.accounts = accounts; this.passwords = passwords; this.current = current;
        this.memberships = memberships; this.playlists = playlists; this.songs = songs;
        this.entries = entries;
    }
    @Transactional
    public AccountResponse register(RegistrationRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new AccountException(400, "Password must be at most 72 UTF-8 bytes");
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        try {
            return AccountResponse.from(accounts.saveAndFlush(new Account(email, passwords.encode(request.password()))));
        } catch (DataIntegrityViolationException exception) {
            throw new AccountException(409, "Unable to register with those details");
        }
    }
    public AccountResponse me() { return AccountResponse.from(current.account()); }
    @Transactional
    public void delete(String password) {
        Account account = current.account();
        if (!passwords.matches(password, account.getPasswordHash()))
            throw new AccountException(401, "Invalid email or password");
        Long owner = account.getId();
        entries.deleteOwned(owner);
        memberships.deleteOwned(owner);
        playlists.deleteOwned(owner);
        songs.deleteOwned(owner);
        accounts.delete(account);
        accounts.flush();
    }
}
