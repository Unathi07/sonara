package com.sonara.models;

import jakarta.persistence.*;

/** A song's place in one playlist. Neither relationship cascades deletion to songs. */
@Entity
@Table(name = "playlist_song",
        uniqueConstraints = @UniqueConstraint(name = "uk_playlist_song", columnNames = {"playlist_id", "song_id"}),
        indexes = @Index(name = "idx_playlist_song_order", columnList = "playlist_id,position"))
public class PlaylistSong {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "playlist_id", nullable = false)
    private Playlist playlist;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "song_id", nullable = false)
    private Song song;

    @Column(nullable = false)
    private int position;

    @Column(name = "owner_id")
    private Long ownerId;

    protected PlaylistSong() {
    }

    public PlaylistSong(Playlist playlist, Song song, int position) {
        this.playlist = playlist;
        this.song = song;
        this.position = position;
        this.ownerId = playlist.getOwnerId();
    }

    public Long getId() { return id; }
    public Song getSong() { return song; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
}
