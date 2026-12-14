/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.net.URI;
import java.util.Optional;

public interface StatusListRefRepository extends JpaRepository<StatusListRefEntity, Long> {
    Optional<StatusListRefEntity> findByUri(URI uri);

    /**
     * Inserts the row if the uri does not exist yet. Returns the new id via RETURNING,
     * or empty on a unique conflict (DO NOTHING).
     */
    @Query(value = "INSERT INTO status_list_reference (uri) VALUES (:uri) "
        + "ON CONFLICT (uri) DO NOTHING RETURNING id", nativeQuery = true)
    Optional<Long> tryInsertByUri(@Param("uri") String uri);
}
