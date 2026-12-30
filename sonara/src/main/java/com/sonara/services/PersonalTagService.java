package com.sonara.services;

import com.sonara.exceptions.JournalEntryException;
import com.sonara.security.CurrentAccount;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PersonalTagService {
    public record TagResponse(Long id, String name) { }
    public record TagPage(List<TagResponse> tags, long total) { }

    private static final RowMapper<TagResponse> TAG = (rs, row) ->
            new TagResponse(rs.getLong("id"), rs.getString("name"));
    private final JdbcTemplate jdbc;
    private final CurrentAccount current;

    public PersonalTagService(JdbcTemplate jdbc, CurrentAccount current) {
        this.jdbc = jdbc;
        this.current = current;
    }

    public TagPage list(int page, int size) {
        if (page < 0 || page > 1_000_000 || size < 1 || size > 100)
            throw invalid("page", "Use page 0–1000000 and size 1–100");
        Long owner = current.id();
        long total = jdbc.queryForObject("SELECT count(*) FROM personal_tag WHERE owner_id=?", Long.class, owner);
        List<TagResponse> tags = jdbc.query(
                "SELECT id, name FROM personal_tag WHERE owner_id=? ORDER BY lower(name), id LIMIT ? OFFSET ?",
                TAG, owner, size, page * size);
        return new TagPage(tags, total);
    }

    public TagResponse get(Long tagId) {
        var result = jdbc.query("SELECT id, name FROM personal_tag WHERE id=? AND owner_id=?", TAG, tagId, current.id());
        if (result.isEmpty()) throw missingTag();
        return result.getFirst();
    }

    @Transactional
    public TagResponse create(String rawName) {
        Long owner = current.id();
        String name = name(rawName);
        try {
            return jdbc.queryForObject("INSERT INTO personal_tag(owner_id, name) VALUES (?,?) RETURNING id, name",
                    TAG, owner, name);
        } catch (DuplicateKeyException ex) {
            throw duplicate();
        }
    }

    @Transactional
    public TagResponse rename(Long tagId, String rawName) {
        Long owner = current.id();
        String name = name(rawName);
        try {
            var result = jdbc.query("UPDATE personal_tag SET name=? WHERE id=? AND owner_id=? RETURNING id, name",
                    TAG, name, tagId, owner);
            if (result.isEmpty()) throw missingTag();
            return result.getFirst();
        } catch (DuplicateKeyException ex) {
            throw duplicate();
        }
    }

    @Transactional
    public void delete(Long tagId) {
        if (jdbc.update("DELETE FROM personal_tag WHERE id=? AND owner_id=?", tagId, current.id()) == 0)
            throw missingTag();
    }

    public List<TagResponse> forEntry(Long entryId) {
        Long owner = current.id();
        requireEntry(entryId, owner, false);
        return attached(entryId, owner);
    }

    /** Replace all selected tags atomically, without editing the note, rating or song. */
    @Transactional
    public List<TagResponse> replaceForEntry(Long entryId, List<Long> requested) {
        Long owner = current.id();
        requireEntry(entryId, owner, true);
        if (requested == null || requested.size() > 20
                || requested.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(requested).size() != requested.size())
            throw invalid("tagIds", "Choose up to 20 distinct positive tag IDs");

        // Lock and validate every selected owned tag before modifying memberships.
        // Acquire locks in ID order so two concurrent replacements can share tags safely.
        for (Long tagId : requested.stream().sorted().toList()) {
            if (jdbc.queryForList("SELECT id FROM personal_tag WHERE id=? AND owner_id=? FOR KEY SHARE",
                    Long.class, tagId, owner).isEmpty()) throw missingTag();
        }
        jdbc.update("DELETE FROM journal_entry_tag WHERE entry_id=? AND owner_id=?", entryId, owner);
        for (Long tagId : requested) {
            jdbc.update("INSERT INTO journal_entry_tag(entry_id, tag_id, owner_id) VALUES (?,?,?)",
                    entryId, tagId, owner);
        }
        return attached(entryId, owner);
    }

    private List<TagResponse> attached(Long entryId, Long owner) {
        return jdbc.query("""
                SELECT t.id, t.name FROM journal_entry_tag m
                JOIN personal_tag t ON t.id=m.tag_id AND t.owner_id=m.owner_id
                WHERE m.entry_id=? AND m.owner_id=? ORDER BY lower(t.name), t.id
                """, TAG, entryId, owner);
    }

    private void requireEntry(Long entryId, Long owner, boolean lock) {
        String sql = "SELECT id FROM journal_entry WHERE id=? AND owner_id=?" + (lock ? " FOR UPDATE" : "");
        if (jdbc.queryForList(sql, Long.class, entryId, owner).isEmpty())
            throw new JournalEntryException(404, "id", "Journal entry was not found");
    }

    private String name(String raw) {
        String normalized = raw == null ? "" : raw.strip();
        if (normalized.isBlank() || normalized.length() > 60 || normalized.codePoints().anyMatch(Character::isISOControl))
            throw invalid("name", "Choose a tag name of 1–60 characters without control characters");
        return normalized;
    }

    private JournalEntryException invalid(String field, String message) {
        return new JournalEntryException(400, field, message);
    }
    private JournalEntryException duplicate() {
        return new JournalEntryException(409, "name", "You already have a tag with that name");
    }
    private JournalEntryException missingTag() {
        return new JournalEntryException(404, "tagId", "Tag was not found");
    }
}
