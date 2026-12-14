/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.app.service;

import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidMasterTokenStatusEntity;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidMasterTokenStatusRepository;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenInfo;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenStatus;
import de.bdr.pidp.revocation.shared.domain.StatusListRef;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class PidMasterTokenServiceIT {

    private static final String TOKEN_ID = UUID.randomUUID().toString();

    @Autowired
    private PidMasterTokenStatusRepository repository;

    @Autowired
    private PidMasterTokenService service;

    @AfterEach
    void tearDown() {
        repository.deleteAllByTokenIDIn(List.of("TokenId1" + TOKEN_ID, "TokenId2" + TOKEN_ID, "TokenId3" + TOKEN_ID));
    }

    @Test
    @Transactional
    void shouldRevokeOldPidMasterTokens() {
        var token1 = new TokenInfo("TokenId1" + TOKEN_ID, "pseudonym-1", "client-ID", Instant.now().plus(Duration.ofDays(730)));
        var token2 = new TokenInfo("TokenId2" + TOKEN_ID, "pseudonym-1", "client-ID", Instant.now().plus(Duration.ofDays(730)));
        var token3 = new TokenInfo("TokenId3" + TOKEN_ID, "pseudonym-1", "client-ID", Instant.now().plus(Duration.ofDays(730)));

        var statuslistUri = URI.create("https://extern.bdr.de/statuslist/");
        var exp = Instant.now().plusSeconds(3600L);

        service.initLifecycle(token1, new StatusListRef(statuslistUri, 1, exp));

        assertThat(service.getLifecycleStatus(token1.tokenID())).isEqualTo(TokenStatus.VALID);

        service.initLifecycle(token2, new StatusListRef(statuslistUri, 2, exp));

        assertThat(service.getLifecycleStatus(token2.tokenID())).isEqualTo(TokenStatus.VALID);
        assertThat(service.getLifecycleStatus(token1.tokenID())).isEqualTo(TokenStatus.VALID);

        service.initLifecycle(token3, new StatusListRef(statuslistUri, 3, exp));

        assertThat(service.getLifecycleStatus(token3.tokenID())).isEqualTo(TokenStatus.VALID);
        assertThat(service.getLifecycleStatus(token2.tokenID())).isEqualTo(TokenStatus.VALID);
        assertThat(service.getLifecycleStatus(token1.tokenID())).isEqualTo(TokenStatus.INVALID);

        var allValidTokens = repository.findAllValidByPseudonymOrderByCreatedAtDesc("pseudonym-1");
        assertThat(allValidTokens).map(PidMasterTokenStatusEntity::getTokenID).containsExactlyInAnyOrder(token2.tokenID(), token3.tokenID());
    }
}
