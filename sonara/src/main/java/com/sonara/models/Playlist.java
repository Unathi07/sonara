package com.sonara.models;

import jakarta.persistence.*;
import java.time.LocalDate;

/** Collection details are separate from both the song catalogue and membership. */
@Entity
public class Playlist {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String context;

    private LocalDate startsOn;
    private LocalDate endsOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CoverPreset coverPreset;

    @Column(name = "owner_id")
    private Long ownerId;
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }

    protected Playlist() {
    }

    public Playlist(String name, String context, LocalDate startsOn, LocalDate endsOn,
                    CoverPreset coverPreset) {
        replaceDetails(name, context, startsOn, endsOn, coverPreset);
    }

    public void replaceDetails(String name, String context, LocalDate startsOn, LocalDate endsOn,
                               CoverPreset coverPreset) {
        this.name = name;
        this.context = context;
        this.startsOn = startsOn;
        this.endsOn = endsOn;
        this.coverPreset = coverPreset;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getContext() { return context; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public CoverPreset getCoverPreset() { return coverPreset; }
}
