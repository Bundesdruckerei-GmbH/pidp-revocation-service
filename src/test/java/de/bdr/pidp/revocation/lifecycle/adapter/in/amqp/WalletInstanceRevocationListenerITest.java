/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.in.amqp;

import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidCredentialLifecycleEntity;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidCredentialLifecycleRepository;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidMasterTokenStatusEntity;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidMasterTokenStatusRepository;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.StatusListServiceAdapter;
import de.bdr.pidp.revocation.lifecycle.app.domain.CredentialInfo;
import de.bdr.pidp.revocation.lifecycle.app.domain.ListInfo;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenInfo;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenStatus;
import de.bdr.pidp.revocation.lifecycle.app.service.PidCredentialService;
import de.bdr.pidp.revocation.lifecycle.app.service.PidMasterTokenService;
import de.bdr.pidp.revocation.monitoring.adapter.out.amqp.WalletInstanceRevocationEventListener;
import de.bdr.pidp.revocation.monitoring.app.domain.WalletInstancesRevocationEvent;
import de.bdr.pidp.revocation.shared.domain.StatusListRef;
import jakarta.persistence.EntityManager;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.test.RabbitListenerTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.verify;

@RabbitListenerTest
@SpringBootTest
class WalletInstanceRevocationListenerITest {

    @Autowired
    private WalletInstanceRevocationEventListener walletInstanceRevocationEventListener;

    @Autowired
    private PidMasterTokenService pidMasterTokenService;

    @Autowired
    private PidCredentialService credentialService;

    @Autowired
    private PidCredentialLifecycleRepository pidCredentialLifecycleRepository;

    @Autowired
    private PidMasterTokenStatusRepository pidMasterTokenStatusRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private StatusListServiceAdapter statusListServiceAdapter;

    @AfterEach
    void cleanup() {
        pidCredentialLifecycleRepository.deleteAll();
        pidMasterTokenStatusRepository.deleteAll();
    }

    @Test
    void shouldRevokeAllPidMasterTokenAndAllAssociatedEntities() {
        // Given
        var exp = Instant.now().plusSeconds(3600L);
        StatusListRef statusListRef = new StatusListRef(URI.create("https://extern.bdr.de/statuslist/" + UUID.randomUUID()), 1, exp);
        StatusListRef statusListRefOther = new StatusListRef(URI.create("https://extern.bdr.de/statuslist/" + UUID.randomUUID()), 1, exp);
        String walletInstanceRefIdentifier = statusListRef.generateIdentifier();

        String pidMasterTokenId1 = "token-id-1-" + UUID.randomUUID();
        String pidMasterTokenId2 = "token-id-2-" + UUID.randomUUID();
        String pidMasterTokenIdOther = "token-id-Other-" + UUID.randomUUID();

        var token1 = new TokenInfo(pidMasterTokenId1, "pseudonym-1", "client-ID", Instant.now().plusSeconds(3600));
        var token2 = new TokenInfo(pidMasterTokenId2, "pseudonym-2", "client-ID", Instant.now().plusSeconds(3600));
        var tokenOther = new TokenInfo(pidMasterTokenIdOther, "pseudonym-Other", "client-ID", Instant.now().plusSeconds(3600));

        pidMasterTokenService.initLifecycle(token1, statusListRef);
        pidMasterTokenService.initLifecycle(token2, statusListRef);
        pidMasterTokenService.initLifecycle(tokenOther, statusListRefOther);

        CredentialInfo credentialInfo11 = createRandomCredentialInfo();
        CredentialInfo credentialInfo12 = createRandomCredentialInfo();
        CredentialInfo credentialInfo21 = createRandomCredentialInfo();
        CredentialInfo credentialInfo22 = createRandomCredentialInfo();
        CredentialInfo credentialInfoOther = createRandomCredentialInfo();

        credentialService.initPidCredentialLifecycle(pidMasterTokenId1, List.of(credentialInfo11, credentialInfo12));
        credentialService.initPidCredentialLifecycle(pidMasterTokenId2, List.of(credentialInfo21, credentialInfo22));
        credentialService.initPidCredentialLifecycle(pidMasterTokenIdOther, List.of(credentialInfoOther));

        var walletInstancesRevocation = new WalletInstancesRevocationEvent(List.of(walletInstanceRefIdentifier), 1L);

        assertThat(pidMasterTokenService.getLifecycleStatus(pidMasterTokenId1))
            .as("Master Token 1 should be INVALID")
            .isEqualTo(TokenStatus.VALID);

        // When
        walletInstanceRevocationEventListener.onApplicationEvent(walletInstancesRevocation); // this function triggert the publication of the message

        // IMPORTANT: Clear JPA cache so that the native query results are loaded
        entityManager.clear();

        // Then
        // 1. Check Master Tokens are INVALID
        await().atMost(Duration.ofSeconds(2)).untilAsserted(() -> {
            assertThat(pidMasterTokenService.getLifecycleStatus(pidMasterTokenId1))
                .as("Master Token 1 should be INVALID")
                .isEqualTo(TokenStatus.INVALID);

            assertThat(pidMasterTokenService.getLifecycleStatus(pidMasterTokenId2))
                .as("Master Token 2 should be INVALID")
                .isEqualTo(TokenStatus.INVALID);

            // 2. Check associated PidCredentialLifecycles are also INVALID
            List<Long> pidMasterTokenStatusEntityIDs = pidMasterTokenStatusRepository.findAllByWalletInstanceRefIn(List.of(walletInstanceRefIdentifier)).stream().map(PidMasterTokenStatusEntity::getId).toList();

            List<PidCredentialLifecycleEntity> allByMasterTokenStatusIdIn = pidCredentialLifecycleRepository.findAll().stream()
                .filter(p -> pidMasterTokenStatusEntityIDs.contains(p.getMasterTokenStatus().getId())).toList();

            assertThat(allByMasterTokenStatusIdIn)
                .as("There should be associated credentials to check")
                .hasSize(4);

            verify(statusListServiceAdapter).updateStatus(List.of(
                new ListInfo(credentialInfo11.uri().toString(), credentialInfo11.index()),
                new ListInfo(credentialInfo12.uri().toString(), credentialInfo12.index()),
                new ListInfo(credentialInfo21.uri().toString(), credentialInfo21.index()),
                new ListInfo(credentialInfo22.uri().toString(), credentialInfo22.index())));
        });
    }

    private static @NonNull CredentialInfo createRandomCredentialInfo() {
        return new CredentialInfo(Instant.now().plusSeconds(60).truncatedTo(ChronoUnit.MICROS), URI.create("https://bdr.de/statusList/" + UUID.randomUUID()), 1);
    }

}
