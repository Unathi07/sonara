package com.sonara.models;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.List;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {
    @EntityGraph(attributePaths = "song")
    Page<JournalEntry> findAllByOwnerId(Long ownerId, Pageable page);
    @EntityGraph(attributePaths = "song")
    Page<JournalEntry> findAllByOwnerIdAndSong_Id(Long ownerId, Long songId, Pageable page);
    @EntityGraph(attributePaths = "song")
    Optional<JournalEntry> findByIdAndOwnerId(Long id, Long ownerId);
    @EntityGraph(attributePaths = "song")
    List<JournalEntry> findAllByOwnerIdAndIdIn(Long ownerId, List<Long> ids);
    @Modifying
    @Query("delete from JournalEntry e where e.ownerId = :owner")
    void deleteOwned(@Param("owner") Long owner);
}
