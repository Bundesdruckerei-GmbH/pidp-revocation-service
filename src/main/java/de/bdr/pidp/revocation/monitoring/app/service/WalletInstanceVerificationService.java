/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.app.service;

import de.bdr.pidp.revocation.monitoring.adapter.out.http.WalletStatusListProviderAdapter;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.WalletInstanceStatusAdapter;
import de.bdr.pidp.revocation.monitoring.app.domain.WalletInstancesRevocationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletInstanceVerificationService {

    private final WalletStatusListProviderAdapter walletStatusListProviderAdapter;
    private final WalletInstanceStatusAdapter walletInstanceStatusAdapter;
    private final ApplicationEventPublisher applicationEventPublisher;

    public Set<Integer> fetchRevokedIndices(URI statusListURI) {
        var statusList = walletStatusListProviderAdapter.fetchStatusList(statusListURI);
        var revokedIndices = statusList.getRevokedIndexes();

        log.atDebug()
            .setMessage("Fetched status list from {} has revoked indices {}")
            .addArgument(() -> statusListURI)
            .addArgument(() -> revokedIndices)
            .log();

        return revokedIndices;
    }

    public void revokeWalletInstances(URI statusListURI, Set<Integer> indices, long runID) {
        var wiref = walletInstanceStatusAdapter.findAllWalletInstanceRefs(statusListURI, indices);
        if (!wiref.isEmpty()) {
            applicationEventPublisher.publishEvent(new WalletInstancesRevocationEvent(wiref, runID));
        }
    }
}
