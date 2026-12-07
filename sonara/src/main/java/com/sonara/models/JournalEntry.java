package com.sonara.models;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** An independent private reflection; never serialized directly by the API. */
@Entity
public class JournalEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "owner_id", nullable = false)
    private Long ownerId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "song_id", nullable = false)
    private Song song;
    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;
    private Integer rating;
    @Column(length = 2000)
    private String note;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected JournalEntry() { }
    public JournalEntry(Long ownerId, Song song, LocalDate date, Integer rating, String note) {
        this.ownerId = ownerId;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        replace(song, date, rating, note);
        this.updatedAt = this.createdAt;
    }
    public void replace(Song song, LocalDate date, Integer rating, String note) {
        this.song = song; this.entryDate = date; this.rating = rating; this.note = note;
        this.updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public Song getSong() { return song; }
    public LocalDate getEntryDate() { return entryDate; }
    public Integer getRating() { return rating; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
