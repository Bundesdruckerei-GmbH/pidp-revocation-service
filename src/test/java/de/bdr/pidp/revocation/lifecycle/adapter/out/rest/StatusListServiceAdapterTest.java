/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.out.rest;

import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.api.DefaultApi;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.api.model.BatchUpdateStatusRequestDTO;
import de.bdr.pidp.revocation.lifecycle.app.domain.ListInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@ExtendWith(MockitoExtension.class)
class StatusListServiceAdapterTest {

    @Mock
    DefaultApi statusListServiceClient;

    private final JsonMapper jsonMapper = new JsonMapper();

    StatusListServiceAdapter statusListServiceAdapter;

    @BeforeEach
    void setUp() {
        statusListServiceAdapter = new StatusListServiceAdapter(statusListServiceClient, jsonMapper);
    }

    @Test
    void itWorks() {
        assertThatNoException().isThrownBy(() -> statusListServiceAdapter.updateStatus(getCredentialInfos()));
    }

    @Test
    void itNotThrowsWhenListNotFoundAtSLS() {
        List<ListInfo> credentialInfos = getCredentialInfos();
        var listUri = credentialInfos.getFirst().listID();
        var msg = """
            {
            "code":"NO_SUCH_LIST",
            "message":"Missing list config %1$s",
            "unknownLists":["%1$s"]
            }""".formatted(listUri);
        HttpClientErrorException e = new HttpClientErrorException(
            HttpStatus.BAD_REQUEST, "Bad Request", msg.getBytes(StandardCharsets.UTF_8), null);
        doThrow(e).when(statusListServiceClient).batchUpdateStatus(any(BatchUpdateStatusRequestDTO.class));
        assertThatNoException().isThrownBy(() -> statusListServiceAdapter.updateStatus(credentialInfos));
    }

    @Test
    void itThrowsOnInvalidParameters() {
        doThrow(RestClientResponseException.class).when(statusListServiceClient).batchUpdateStatus(any(BatchUpdateStatusRequestDTO.class));
        var issuance = getCredentialInfos();
        assertThatThrownBy(() -> statusListServiceAdapter.updateStatus(issuance))
            .isInstanceOf(RestClientResponseException.class);
    }

    private List<ListInfo> getCredentialInfos() {
        return List.of(new ListInfo("https://bdr.de/statusList/" + UUID.randomUUID(), 1));
    }
}
