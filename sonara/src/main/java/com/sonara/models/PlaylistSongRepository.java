package com.sonara.models;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface PlaylistSongRepository extends JpaRepository<PlaylistSong, Long> {
    @Query("select ps from PlaylistSong ps join fetch ps.song where ps.playlist.id = :playlistId order by ps.position, ps.id")
    List<PlaylistSong> findOrdered(@Param("playlistId") Long playlistId);

    @Modifying
    @Query("delete from PlaylistSong ps where ps.playlist.id = :playlistId")
    void deleteMemberships(@Param("playlistId") Long playlistId);
    @Modifying
    @Query("delete from PlaylistSong ps where ps.ownerId = :owner")
    void deleteOwned(@Param("owner") Long owner);
}
