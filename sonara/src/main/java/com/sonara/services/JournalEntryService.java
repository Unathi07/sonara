package com.sonara.services;

import com.sonara.exceptions.JournalEntryException;
import com.sonara.exceptions.SongNotFoundException;
import com.sonara.models.*;
import com.sonara.requests.JournalEntryRequest;
import com.sonara.responses.JournalEntryResponse;
import com.sonara.security.CurrentAccount;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.ZoneOffset;

@Service
@Transactional(readOnly = true)
public class JournalEntryService {
    private final JournalEntryRepository entries;
    private final SongRepository songs;
    private final CurrentAccount current;
    public JournalEntryService(JournalEntryRepository entries, SongRepository songs, CurrentAccount current) {
        this.entries = entries; this.songs = songs; this.current = current;
    }
    public Page<JournalEntryResponse> list(Long songId, int page, int size) {
        if (page < 0 || page > 1_000_000 || size < 1 || size > 100)
            throw new JournalEntryException(400, "page", "Use page 0–1000000 and size 1–100");
        Long owner = current.id();
        if (songId != null) ownedSong(songId, owner);
        var paging = PageRequest.of(page, size, Sort.by(Sort.Order.desc("entryDate"), Sort.Order.desc("id")));
        return (songId == null ? entries.findAllByOwnerId(owner, paging)
                : entries.findAllByOwnerIdAndSong_Id(owner, songId, paging)).map(JournalEntryResponse::from);
    }
    public JournalEntryResponse get(Long id) { return JournalEntryResponse.from(owned(id)); }
    @Transactional
    public JournalEntryResponse create(JournalEntryRequest request) {
        Long owner = current.id();
        var entry = new JournalEntry(owner, ownedSong(request.songId(), owner), date(request.entryDate()), request.rating(), note(request.note()));
        return JournalEntryResponse.from(entries.saveAndFlush(entry));
    }
    @Transactional
    public JournalEntryResponse update(Long id, JournalEntryRequest request) {
        var entry = owned(id);
        entry.replace(ownedSong(request.songId(), current.id()), date(request.entryDate()), request.rating(), note(request.note()));
        return JournalEntryResponse.from(entries.saveAndFlush(entry));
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
