package com.sonara.models;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface PlaylistRepository extends JpaRepository<Playlist, Long> {
    // Serialize edits to one playlist so concurrent appends/removals cannot lose positions.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Playlist p where p.id = :id")
    Optional<Playlist> findForUpdate(@Param("id") Long id);
}
