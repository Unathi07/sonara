package com.sonara.services;

import com.sonara.exceptions.SongNotFoundException;
import com.sonara.models.Song;
import com.sonara.models.SongRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Handles operations related to songs
 */

@Service
public class SongService {
    private final SongRepository songRepository;

    public SongService(SongRepository songRepository) {
        this.songRepository = songRepository;
    }

    public List<Song> getAllSongs(){
        return songRepository.findAll();
    }

    public Song getSongById(Long id) {
        return songRepository.findById(id).orElseThrow(() -> new SongNotFoundException(id));
    }

    public Song createSong(Song song) {
        return songRepository.save(song);
    }

    @Transactional
    public void deleteSong(Long id) {
        songRepository.delete(getSongById(id));
    }

    @Transactional
    public Song updateSong(Long id, Song updatedSong) {
        Song existingSong = getSongById(id);
        existingSong.setTitle(updatedSong.getTitle());
        existingSong.setArtist(updatedSong.getArtist());
        existingSong.setGenre(updatedSong.getGenre());
        existingSong.setDurationSeconds(updatedSong.getDurationSeconds());
        return songRepository.save(existingSong);
    }
}
