/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.persistence;

import de.bdr.pidp.revocation.shared.domain.StatusListRef;
import org.jspecify.annotations.NullMarked;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

@NullMarked
@Component
public class WalletInstanceStatusAdapter {

    private final StatusListRefRepository statusListRepo;
    private final WalletInstanceStatusRefRepository walletStatusRepo;

    public WalletInstanceStatusAdapter(
        StatusListRefRepository statusListRepo,
        WalletInstanceStatusRefRepository walletStatusRepo
    ) {
        this.statusListRepo = statusListRepo;
        this.walletStatusRepo = walletStatusRepo;
    }

    @Transactional
    public String saveStatusListRef(StatusListRef statusListRef) {
        var walletRef = statusListRef.generateIdentifier();
        var statusListId = findOrCreateStatusListRefId(statusListRef.uri());

        walletStatusRepo.upsertWalletInstanceStatus(
            walletRef,
            statusListRef.index(),
            statusListId,
            statusListRef.expires()
        );
        return walletRef;
    }

    private Long findOrCreateStatusListRefId(URI uri) {
        // fast path: row already exists
        var existing = statusListRepo.findByUri(uri);
        if (existing.isPresent()) {
            return existing.get().getId();
        }
        // slow path: atomic insert, fall back to find on concurrent insert
        return statusListRepo.tryInsertByUri(uri.toString())
            .orElseGet(() -> statusListRepo.findByUri(uri)
            .map(StatusListRefEntity::getId)
            .orElseThrow(() -> new IllegalStateException(
                "Status list reference not found for uri: " + uri)));
    }

    public List<String> findAllWalletInstanceRefs(URI statusListURI, Set<Integer> indices) {
        var found = walletStatusRepo.findAllByStatusListRefEntity_UriAndStatusListIndexIn(statusListURI, indices);
        return found.stream()
            .filter(Predicate.not(WalletInstanceStatusRefEntity::isExpired))
            .map(WalletInstanceStatusRefEntity::getWalletInstanceReference)
            .toList();
    }
}
