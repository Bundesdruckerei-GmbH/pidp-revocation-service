/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.app.service;

import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefRepository;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.WalletInstanceStatusRefEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.WalletInstanceStatusRefRepository;
import de.bdr.pidp.revocation.monitoring.app.domain.WalletInstancesRevocationEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.PublishedEvents;

import java.net.URI;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ApplicationModuleTest(verifyAutomatically = false)
class WalletInstanceVerificationServiceIT {

    @Autowired
    private WalletInstanceVerificationService service;

    @Autowired
    private StatusListRefRepository statusListRefRepository;

    @Autowired
    private WalletInstanceStatusRefRepository walletInstanceStatusRefRepository;

    private StatusListRefEntity statusListRefEntity;
    private WalletInstanceStatusRefEntity walletInstanceStatusRefEntity;

    @BeforeEach
    void setUp() {
        var statusListRef = new StatusListRefEntity(URI.create("http://bdr.de/status-list/" + UUID.randomUUID()));
        statusListRefEntity = statusListRefRepository.save(statusListRef);
        var exp = Instant.now().plusSeconds(3600L);
        var wiStatusRef = new WalletInstanceStatusRefEntity(UUID.randomUUID().toString(), 3, statusListRefEntity, exp);
        walletInstanceStatusRefEntity = walletInstanceStatusRefRepository.save(wiStatusRef);
    }

    @AfterEach
    void tearDown() {
        walletInstanceStatusRefRepository.delete(walletInstanceStatusRefEntity);
        statusListRefRepository.delete(statusListRefEntity);
    }

    @Test
    void shouldFindWalletInstanceAndSendRevocationEvent(PublishedEvents events) {
        var runID = 17;

        service.revokeWalletInstances(statusListRefEntity.getUri(), Set.of(walletInstanceStatusRefEntity.getStatusListIndex()), runID);

        assertThat(events.ofType(WalletInstancesRevocationEvent.class))
            .hasSize(1)
            .first()
            .satisfies(event -> {
                assertThat(event.refs()).contains(walletInstanceStatusRefEntity.getWalletInstanceReference());
                assertThat(event.verificationRunID()).isEqualTo(runID);
            });
    }

    @Test
    void shouldFindNoWalletInstance(PublishedEvents events) {
        var runID = 18;

        service.revokeWalletInstances(statusListRefEntity.getUri(), Set.of(5, 6, 7), runID);

        assertThat(events.ofType(WalletInstancesRevocationEvent.class)).isEmpty();
    }
}
