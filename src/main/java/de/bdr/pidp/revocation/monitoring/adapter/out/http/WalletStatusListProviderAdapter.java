/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.http;

import com.nimbusds.jwt.SignedJWT;
import de.bdr.pidp.revocation.monitoring.app.domain.StatusList;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.text.ParseException;

@Service
public class WalletStatusListProviderAdapter {
    private static final String STATUS_LIST_TOKEN_TYPE = "application";
    private static final String STATUS_LIST_TOKEN_SUB_TYPE = "statuslist+jwt";
    protected static final MediaType STATUS_LIST_TOKEN_MEDIA_TYPE = new MediaType(STATUS_LIST_TOKEN_TYPE, STATUS_LIST_TOKEN_SUB_TYPE);

    private final RestClient restClient;
    private final StatusListTokenVerifier verifier;

    public WalletStatusListProviderAdapter(RestClient.Builder restClientBuilder, StatusListTokenVerifier verifier) {
        this.restClient = restClientBuilder.defaultHeader(HttpHeaders.ACCEPT, STATUS_LIST_TOKEN_MEDIA_TYPE.toString()).build();
        this.verifier = verifier;
    }

    /**
     * Retrieves the status list from the URL and verifies the SignedJWT.
     *
     * @param statusListUri the target-URI
     * @return the verified token status list
     * @throws StatusListUnavailableException in the case of transient network or HTTP errors
     * @throws StatusListInvalidException in the case of incorrect content types, signature errors, or malformed JWTs
     */
    public StatusList fetchStatusList(URI statusListUri) {
        ResponseEntity<String> response;
        try {
            response = restClient.get()
                .uri(statusListUri)
                .retrieve()
                .toEntity(String.class);
        } catch (ResourceAccessException e) {
            throw new StatusListUnavailableException("Network or timeout error occurred while fetching status list", e);
        } catch (RestClientResponseException e) {
            var status = e.getStatusCode();
            switch (status) {
                case HttpStatus.REQUEST_TIMEOUT, HttpStatus.MISDIRECTED_REQUEST, HttpStatus.TOO_EARLY, HttpStatus.TOO_MANY_REQUESTS ->
                    throw new StatusListUnavailableException("Status list temporarily unavailable (HTTP " + status + ")", e);
                case HttpStatus h when h.is5xxServerError() ->
                    throw new StatusListUnavailableException("Status list temporarily unavailable (HTTP " + status + ")", e);
                default ->
                    throw new StatusListInvalidException("Status list request rejected (HTTP " + status + ")", e);
            }
        } catch (RuntimeException e) {
            throw new StatusListInvalidException("Unexpected error while fetching status list", e);
        }

        MediaType contentType = response.getHeaders().getContentType();
        if (!STATUS_LIST_TOKEN_MEDIA_TYPE.includes(contentType)) {
            throw new StatusListInvalidException("Invalid Content-Type: expected '" + STATUS_LIST_TOKEN_MEDIA_TYPE + "' but was '" + contentType + "'");
        }

        String jwtString = response.getBody();
        if (jwtString == null) {
            throw new StatusListInvalidException("Status list response body is empty");
        }

        try {
            SignedJWT signedJWT = SignedJWT.parse(jwtString);

            StatusListTokenVerifier.StatusListValues statusListValues = verifier.verify(signedJWT, statusListUri);

            return new StatusList(statusListValues.statusList());
        } catch (ParseException e) {
            throw new StatusListInvalidException("Malformed JWT in status list response", e);
        }
    }
}
