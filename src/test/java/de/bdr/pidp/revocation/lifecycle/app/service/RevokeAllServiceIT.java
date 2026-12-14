/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.app.service;

import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.LifecycleStatus;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidCredentialLifecycleEntity;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidCredentialLifecycleRepository;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidMasterTokenStatusEntity;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidMasterTokenStatusRepository;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.StatusListServiceAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest
class RevokeAllServiceIT {

    private static final Instant TIME_IN_FUTURE = Instant.now().plus(Duration.ofDays(730));

    @Autowired
    private PidMasterTokenStatusRepository tokenRepository;

    @Autowired
    private PidCredentialLifecycleRepository credentialRepository;

    @MockitoSpyBean
    private PidMasterTokenService tokenService;

    @MockitoSpyBean
    private PidCredentialService credentialService;

    @MockitoBean
    private StatusListServiceAdapter statusListServiceAdapter;

    @Autowired
    private RevokeAllService subject;

    @AfterEach
    void tearDown() {
        credentialRepository.deleteAll();
        tokenRepository.deleteAll();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldStartRevocation(boolean revokePMTs) {
        // given
        prepareRepositories();
        var nrValidPMTs = getNrValidPMTs();

        // when
        subject.revokeAll(revokePMTs);

        // then
        assertThat(credentialRepository.findAllValidAndNotExpired(10)).isEmpty();
        if (revokePMTs) {
            assertThat(getNrValidPMTs()).isZero();
        } else {
            assertThat(getNrValidPMTs()).isEqualTo(nrValidPMTs);
        }
        // we have two pages of PMTs and one remaining PID
        verify(statusListServiceAdapter, times(3)).updateStatus(any());
    }

    private long getNrValidPMTs() {
        long nrValidPMTs = 0;
        Pageable pageable = PageRequest.of(0, RevokeAllService.PMT_PAGE_SIZE);
        Page<Long> page;
        do {
            page = tokenRepository.findAllValidAndNotExpired(pageable);
            nrValidPMTs += page.getNumberOfElements();
            pageable = pageable.next();
        }
        while (page.hasNext());

        return nrValidPMTs;
    }

    private void prepareRepositories() {
        for (int i = 0; i < RevokeAllService.PMT_PAGE_SIZE + 1; i++) {
            String uuid = UUID.randomUUID().toString();
            var tokenEntity = new PidMasterTokenStatusEntity(uuid, uuid, uuid, TIME_IN_FUTURE);
            tokenRepository.save(tokenEntity);
            var listId = URI.create("http://localhost:8080/" + uuid);
            for (int j = 0; j < 10; j++) {
                var credentialEntity = new PidCredentialLifecycleEntity(listId, j, TIME_IN_FUTURE, tokenEntity);
                credentialRepository.save(credentialEntity);
            }
        }
        // should never occur: a remaining credential is valid, but according pmt is invalid.
        String uuid = UUID.randomUUID().toString();
        var tokenEntity = new PidMasterTokenStatusEntity(uuid, uuid, uuid, TIME_IN_FUTURE);
        tokenEntity.setLifecycleStatus(LifecycleStatus.INVALID);
        tokenRepository.save(tokenEntity);
        var listId = URI.create("http://localhost:8080/" + uuid);
        var credentialEntity = new PidCredentialLifecycleEntity(listId, 17, TIME_IN_FUTURE, tokenEntity);
        credentialRepository.save(credentialEntity);
    }
}
