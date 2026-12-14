/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.out.rest;


import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.api.DefaultApi;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.api.model.BatchUpdateStatusRequestDTO;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.api.model.ErrorResponseDTO;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.api.model.ReferenceDTO;
import de.bdr.pidp.revocation.lifecycle.app.domain.ListInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Component
public class StatusListServiceAdapter {
    private static final Integer REVOKED_PID_STATUS_VALUE = 1;

    private final DefaultApi statusListServiceClient;
    private final JsonMapper jsonMapper;

    public void updateStatus(List<ListInfo> credentialInfos) {
        if (credentialInfos.isEmpty()) {
            return;
        }

        List<ReferenceDTO> references = new ArrayList<>(credentialInfos.stream()
            .map(c -> new ReferenceDTO().uri(c.listID()).index(c.listIndex()))
            .toList());

        while (!references.isEmpty()) {
            var batchUpdateStatusRequest = new BatchUpdateStatusRequestDTO()
                .statusListReferences(references)
                .value(REVOKED_PID_STATUS_VALUE);

            logNotification(references);

            try {
                statusListServiceClient.batchUpdateStatus(batchUpdateStatusRequest);
                return;
            } catch (HttpClientErrorException e) {
                var responseBody = e.getResponseBodyAsString();
                if (isMissingListResponse(e.getStatusCode(), responseBody)) {
                    log.error("At least one of the status lists not found at SLS: {}", responseBody);
                    // removes unknown lists from references
                    calcRemainingReferences(e, responseBody, references);
                } else {
                    throw e;
                }
            }
        }
    }

    private void calcRemainingReferences(HttpClientErrorException e, String responseBody, List<ReferenceDTO> references) {
        try {
            var errorResponse = jsonMapper.readValue(responseBody, ErrorResponseDTO.class);
            if (errorResponse.getUnknownLists() != null) {
                var unknownLists = errorResponse.getUnknownLists();
                boolean removed = references.removeIf(ref -> unknownLists.contains(ref.getUri()));
                if (removed) {
                    log.info("Removed {} unknown lists. Remaining references: {}", unknownLists.size(), references.size());
                } else {
                    log.warn("NO_SUCH_LIST error received, but no matching references found to remove.");
                    throw e;
                }
            } else {
                throw e;
            }
        } catch (JacksonException je) {
            log.error("Failed to parse error response from SLS", je);
            throw e;
        }
    }

    private static boolean isMissingListResponse(HttpStatusCode httpStatusCode, String responseBody) {
        return httpStatusCode.equals(HttpStatus.BAD_REQUEST) && responseBody.contains("NO_SUCH_LIST");
    }

    private static void logNotification(List<ReferenceDTO> references) {
        if (references.size() < 10) {
            log.info("Notifying status service for references: {}", references);
        } else {
            log.info("Notifying status service for count of references: {}", references.size());
        }
    }
}
