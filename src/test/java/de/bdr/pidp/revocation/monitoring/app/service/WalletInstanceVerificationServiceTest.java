/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.app.service;

import de.bdr.pidp.revocation.monitoring.adapter.out.http.WalletStatusListProviderAdapter;
import de.bdr.pidp.revocation.monitoring.app.domain.StatusList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

@ExtendWith(MockitoExtension.class)
class WalletInstanceVerificationServiceTest {

    @Mock
    private WalletStatusListProviderAdapter walletStatusListProviderAdapter;

    @InjectMocks
    private WalletInstanceVerificationService subject;

    private final URI statusListUri = URI.create("https://example.com/sl1");

    @Test
    void shouldFetchIndices() {
        var statusList = new StatusList(1, "eJxjTQAAAGwAZg");
        doReturn(statusList).when(walletStatusListProviderAdapter).fetchStatusList(statusListUri);

        var indices = subject.fetchRevokedIndices(statusListUri);

        assertThat(indices).containsExactly(0, 2, 13, 14);
    }
}
