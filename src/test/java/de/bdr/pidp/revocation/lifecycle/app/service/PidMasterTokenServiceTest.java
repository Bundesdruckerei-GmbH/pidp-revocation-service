/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.app.service;

import ch.qos.logback.classic.Level;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidCredentialLifecycleAdapter;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidMasterTokenStatusAdapter;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.StatusListServiceAdapter;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenIDAlreadyExistsException;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenInfo;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenNotFoundException;
import de.bdr.pidp.revocation.lifecycle.port.out.StatusListRegistrationPort;
import de.bdr.pidp.revocation.shared.domain.StatusListRef;
import de.bdr.pidp.revocation.util.log.LogEvents;
import de.bdr.pidp.revocation.util.log.TestLogEvents;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

class PidMasterTokenServiceTest {

    private final PidMasterTokenStatusAdapter adapterMock = mock(PidMasterTokenStatusAdapter.class);
    private final PidCredentialLifecycleAdapter pidCredentialLifecycleAdapterMock = mock(PidCredentialLifecycleAdapter.class);
    private final StatusListRegistrationPort statLRegistrationMock = mock(StatusListRegistrationPort.class);
    private final StatusListServiceAdapter statusListServiceAdapterMock = mock(StatusListServiceAdapter.class);
    private final PidMasterTokenService subject = new PidMasterTokenService(adapterMock, pidCredentialLifecycleAdapterMock, statLRegistrationMock, statusListServiceAdapterMock);

    @Test
    void shouldInitLifecycleWithoutWalletInstStatListRef() {
        var info = new TokenInfo("unique", "pseudo", "client-ID", Instant.parse("2050-05-07T10:00:00Z"));
        assertThatNoException().isThrownBy(() -> subject.initLifecycle(info, null));
    }

    @Test
    void shouldInitLifecycle() {
        var info = new TokenInfo("unique", "pseudo", "client-ID", Instant.parse("2050-05-07T10:00:00Z"));
        var exp = Instant.now().plusSeconds(3600L);
        var statL = new StatusListRef(URI.create("https://bdr.de/status-list"), 1, exp);
        assertThatNoException().isThrownBy(() -> subject.initLifecycle(info, statL));
    }

    @Test
    @LogEvents(PidMasterTokenService.class)
    void shouldLogSecurityLogWhenTokenIDAlreadyExists(TestLogEvents.Capturer capturer) {
        doThrow(TokenIDAlreadyExistsException.class).when(adapterMock).initLifecycle(any(), any());

        var info = new TokenInfo("duplicate", "pseudo", "client-ID", Instant.parse("2050-05-07T10:00:00Z"));
        var exp = Instant.now().plusSeconds(3600L);
        var statL = new StatusListRef(URI.create("https://bdr.de/status-list"), 1, exp);
        assertThatThrownBy(() -> subject.initLifecycle(info, statL))
            .isInstanceOf(TokenIDAlreadyExistsException.class);

        assertThat(capturer.events()).anySatisfy(e -> {
            assertThat(e.getFormattedMessage()).contains("Lifecycle initialization for existing token ID attempted");
            assertThat(e.getLevel()).isEqualTo(Level.ERROR);
            assertThat(e).matches(TestLogEvents.hasMDCProperty("logType", "security"));
        });
    }

    @Test
    void shouldUpdateStatusListRef() {
        doReturn(true).when(adapterMock).updateStatusListRef(anyString(), anyString());
        doReturn(new StatusListRegistrationPort.Registration("someRef")).when(statLRegistrationMock).register(any());
        var tokenID = UUID.randomUUID().toString();
        var exp = Instant.now().plusSeconds(3600L);
        var statL = new StatusListRef(URI.create("https://bdr.de/status-list"), 1, exp);

        assertThatNoException().isThrownBy(() -> subject.updateLifecycleStatusListRef(tokenID, statL));
    }

    @Test
    void shouldThrowOnUpdateUnknownStatusListRef() {
        doReturn(false).when(adapterMock).updateStatusListRef(anyString(), anyString());
        doReturn(new StatusListRegistrationPort.Registration("someRef")).when(statLRegistrationMock).register(any());
        var tokenID = UUID.randomUUID().toString();
        var exp = Instant.now().plusSeconds(3600L);
        var statL = new StatusListRef(URI.create("https://bdr.de/status-list"), 1, exp);

        assertThatThrownBy(() -> subject.updateLifecycleStatusListRef(tokenID, statL))
            .isInstanceOf(TokenNotFoundException.class);
    }
}
