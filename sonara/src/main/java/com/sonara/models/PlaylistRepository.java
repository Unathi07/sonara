package com.sonara.models;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface PlaylistRepository extends JpaRepository<Playlist, Long> {
    // Serialize edits to one playlist so concurrent appends/removals cannot lose positions.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Playlist p where p.id = :id and p.ownerId = :owner")
    Optional<Playlist> findForUpdate(@Param("id") Long id, @Param("owner") Long owner);

    Optional<Playlist> findByIdAndOwnerId(Long id, Long ownerId);
    Page<Playlist> findAllByOwnerId(Long ownerId, Pageable pageable);
    @Modifying
    @Query("delete from Playlist p where p.ownerId = :owner")
    void deleteOwned(@Param("owner") Long owner);
}
