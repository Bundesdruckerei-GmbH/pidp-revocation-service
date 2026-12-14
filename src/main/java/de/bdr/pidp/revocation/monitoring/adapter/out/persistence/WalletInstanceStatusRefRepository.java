/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.net.URI;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WalletInstanceStatusRefRepository extends JpaRepository<WalletInstanceStatusRefEntity, Long> {
    Optional<WalletInstanceStatusRefEntity> findByWalletInstanceReference(String walletInstanceReference);
    List<WalletInstanceStatusRefEntity> findAllByStatusListRefEntity_UriAndStatusListIndexIn(URI statusListRefEntityUri, Collection<Integer> statusListIndices);

    /**
     * Atomic upsert on the unique wallet_instance_reference. Inserts if absent,
     * otherwise only updates expires_at.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "INSERT INTO wallet_instance_status_reference "
        + "(wallet_instance_reference, status_list_index, expires_at, status_list_reference_id) "
        + "VALUES (:walletInstanceReference, :statusListIndex, :expiresAt, :statusListReferenceId) "
        + "ON CONFLICT (wallet_instance_reference) DO UPDATE SET expires_at = EXCLUDED.expires_at",
        nativeQuery = true)
    void upsertWalletInstanceStatus(
        @Param("walletInstanceReference") String walletInstanceReference,
        @Param("statusListIndex") int statusListIndex,
        @Param("statusListReferenceId") Long statusListReferenceId,
        @Param("expiresAt") Instant expiresAt
    );
}
