package com.sonara.services;

import com.sonara.exceptions.JournalEntryException;
import com.sonara.exceptions.SongNotFoundException;
import com.sonara.models.*;
import com.sonara.requests.JournalEntryRequest;
import com.sonara.responses.JournalEntryResponse;
import com.sonara.security.CurrentAccount;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class JournalEntryService {
    private final JournalEntryRepository entries;
    private final SongRepository songs;
    private final CurrentAccount current;
    private final PersonalTagService tags;
    private final JdbcTemplate jdbc;
    public JournalEntryService(JournalEntryRepository entries, SongRepository songs, CurrentAccount current,
                               PersonalTagService tags, JdbcTemplate jdbc) {
        this.entries = entries; this.songs = songs; this.current = current; this.tags = tags; this.jdbc = jdbc;
    }
    public Page<JournalEntryResponse> list(Long songId, String q, LocalDate from, LocalDate until,
                                           List<Long> tagIds, int page, int size) {
        if (page < 0 || page > 1_000_000 || size < 1 || size > 100)
            throw new JournalEntryException(400, "page", "Use page 0–1000000 and size 1–100");
        Long owner = current.id();
        if (songId != null) ownedSong(songId, owner);
        String query = q == null ? "" : q.strip();
        if (query.length() > 200 || query.indexOf('\0') >= 0) throw new JournalEntryException(400, "q", "Search must be at most 200 characters");
        if (from != null) date(from);
        if (until != null) date(until);
        if (from != null && until != null && from.isAfter(until))
            throw new JournalEntryException(400, "from", "The start date must not be after the end date");
        List<Long> selected = tagIds == null ? List.of() : tagIds;
        tags.validateOwnedSelection(selected, owner, false);

        // Every count and ID query has the same owner-scoped predicates.
        StringBuilder where = new StringBuilder(" FROM journal_entry e JOIN song s ON s.id=e.song_id AND s.owner_id=e.owner_id WHERE e.owner_id=?");
        List<Object> args = new ArrayList<>(); args.add(owner);
        if (songId != null) { where.append(" AND e.song_id=?"); args.add(songId); }
        if (from != null) { where.append(" AND e.entry_date>=?"); args.add(from); }
        if (until != null) { where.append(" AND e.entry_date<=?"); args.add(until); }
        if (!query.isEmpty()) {
            // Literal substring search: percent and underscore are not SQL wildcards.
            where.append("""
                     AND (strpos(lower(s.title),lower(?))>0 OR strpos(lower(s.artist),lower(?))>0
                     OR strpos(lower(coalesce(e.note,'')),lower(?))>0
                     OR EXISTS (SELECT 1 FROM journal_entry_tag m JOIN personal_tag t ON t.id=m.tag_id AND t.owner_id=m.owner_id
                     WHERE m.entry_id=e.id AND m.owner_id=e.owner_id AND strpos(lower(t.name),lower(?))>0))
                    """);
            for (int i = 0; i < 4; i++) args.add(query);
        }
        // All selected tags must be present; combine with text/date using AND.
        for (Long tagId : selected) {
            where.append(" AND EXISTS (SELECT 1 FROM journal_entry_tag m WHERE m.entry_id=e.id AND m.owner_id=e.owner_id AND m.tag_id=?)");
            args.add(tagId);
        }
        long total = jdbc.queryForObject("SELECT count(*)" + where, Long.class, args.toArray());
        args.add(size); args.add(page * size);
        List<Long> ids = jdbc.queryForList("SELECT e.id" + where + " ORDER BY e.entry_date DESC,e.id DESC LIMIT ? OFFSET ?",
                Long.class, args.toArray());
        var paging = PageRequest.of(page, size, Sort.by(Sort.Order.desc("entryDate"), Sort.Order.desc("id")));
        if (ids.isEmpty()) return new PageImpl<>(List.of(), paging, total);
        var byId = entries.findAllByOwnerIdAndIdIn(owner, ids).stream()
                .collect(Collectors.toMap(JournalEntry::getId, Function.identity()));
        var entryTags = tags.forEntries(ids, owner);
        var content = ids.stream().map(byId::get).filter(Objects::nonNull)
                .map(entry -> JournalEntryResponse.from(entry, entryTags.getOrDefault(entry.getId(), List.of()))).toList();
        return new PageImpl<>(content, paging, total);
    }
    public JournalEntryResponse get(Long id) {
        var entry = owned(id);
        return JournalEntryResponse.from(entry, tags.forEntry(id));
    }
    @Transactional
    public JournalEntryResponse create(JournalEntryRequest request) {
        Long owner = current.id();
        var entry = new JournalEntry(owner, ownedSong(request.songId(), owner), date(request.entryDate()), request.rating(), note(request.note()));
        entries.saveAndFlush(entry);
        var selected = request.tagIds() == null ? List.<PersonalTagService.TagResponse>of() : tags.replaceForEntry(entry.getId(), request.tagIds());
        return JournalEntryResponse.from(entry, selected);
    }
    @Transactional
    public JournalEntryResponse update(Long id, JournalEntryRequest request) {
        var entry = owned(id);
        entry.replace(ownedSong(request.songId(), current.id()), date(request.entryDate()), request.rating(), note(request.note()));
        entries.saveAndFlush(entry);
        // Absent/null tagIds preserves old selections; [] deliberately clears them.
        var selected = request.tagIds() == null ? tags.forEntry(id) : tags.replaceForEntry(id, request.tagIds());
        return JournalEntryResponse.from(entry, selected);
    }
    @Transactional
    public void delete(Long id) { entries.delete(owned(id)); entries.flush(); }
    private JournalEntry owned(Long id) {
        return entries.findByIdAndOwnerId(id, current.id()).orElseThrow(() -> new JournalEntryException(404, "id", "Journal entry was not found"));
    }
    private Song ownedSong(Long id, Long owner) {
        return songs.findByIdAndOwnerId(id, owner).orElseThrow(() -> new SongNotFoundException(id));
    }
    private LocalDate date(LocalDate date) {
        LocalDate value = date == null ? LocalDate.now(ZoneOffset.UTC) : date;
        if (value.getYear() < 1 || value.getYear() > 9999)
            throw new JournalEntryException(400, "entryDate", "Choose a date between years 0001 and 9999");
        return value;
    }
    private String note(String note) { return note == null || note.isBlank() ? null : note; }
}
