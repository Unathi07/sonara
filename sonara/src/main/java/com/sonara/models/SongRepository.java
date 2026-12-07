package com.sonara.models;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

/**
 * Provides database operations for the Song entity.
 */
public interface SongRepository extends JpaRepository<Song, Long>, JpaSpecificationExecutor<Song> {
    Optional<Song> findByIdAndOwnerId(Long id, Long ownerId);
    @Modifying
    @Query("delete from Song s where s.ownerId = :owner")
    void deleteOwned(@Param("owner") Long owner);
}
