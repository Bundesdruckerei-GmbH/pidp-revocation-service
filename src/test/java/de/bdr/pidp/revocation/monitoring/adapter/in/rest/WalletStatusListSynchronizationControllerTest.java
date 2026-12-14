/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.rest;

import de.bdr.pidp.revocation.management.adapter.in.rest.api.model.ErrorResponseDTO;
import de.bdr.pidp.revocation.management.adapter.in.rest.api.model.SyncResponseDTO;
import de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance.VerificationExecutionContextKeys;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessedWalletStatusListTokenRepository;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefRepository;
import de.bdr.pidp.revocation.monitoring.app.service.WalletInstanceVerificationService;
import de.bdr.pidp.revocation.shared.domain.RecoverableException;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WalletStatusListSynchronizationControllerTest {
    @LocalServerPort
    private int port;

    @Value("${revocation.api-keys.default-api-key}")
    private String apiKey;

    @MockitoBean
    private WalletInstanceVerificationService walletInstanceVerificationService;

    @Autowired
    private StatusListRefRepository statusListRefRepository;

    @Autowired
    private ProcessedWalletStatusListTokenRepository processedWalletStatusListTokenRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private StatusListRefEntity entity;
    @Autowired
    private JobRepository jobRepository;

    @BeforeEach
    void setUp() {
        var dummy = new StatusListRefEntity(URI.create("http://bdr.de/status-list/" + UUID.randomUUID()));
        entity = statusListRefRepository.save(dummy);

        Set<Integer> revokedIndices = Set.of(1, 2, 3, 5, 8);
        lenient().doReturn(revokedIndices).when(walletInstanceVerificationService).fetchRevokedIndices(any());
    }

    @AfterEach
    void tearDown() {
        var ts = transactionManager.getTransaction(null);
        processedWalletStatusListTokenRepository.deleteAllByStatusListRefEntityIn(List.of(entity));
        statusListRefRepository.delete(entity);
        transactionManager.commit(ts);
    }

    @Test
    void startJobSuccessfully() {
        var response = given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .post("/wallet-status-list/synchronization")
            .then()
            .statusCode(HttpStatus.CREATED.value())
            .extract().body().as(SyncResponseDTO.class);

        verifyExitStatus(response.getVerificationRunID(), ExitStatus.COMPLETED);
    }

    @Test
    void restartJobSuccessfully() {
        doThrow(new RecoverableException("something") {}).when(walletInstanceVerificationService).fetchRevokedIndices(any());

        var response = given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .post("/wallet-status-list/synchronization")
            .then()
            .statusCode(HttpStatus.CREATED.value())
            .extract().body().as(SyncResponseDTO.class);

        verifyExitStatus(response.getVerificationRunID(), ExitStatus.FAILED);

        // --- restart ---
        Set<Integer> revokedIndices = Set.of(1, 2, 3, 5, 8);
        doReturn(revokedIndices).when(walletInstanceVerificationService).fetchRevokedIndices(any());

        given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .post("/wallet-status-list/synchronization/{runID}", response.getVerificationRunID())
            .then()
            .statusCode(HttpStatus.CREATED.value());

        verifyExitStatus(response.getVerificationRunID(), ExitStatus.COMPLETED);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalid-value"})
    void missingOrInvalidApiKeyOnStart(@Nullable String invalidApiKey) {
        var headers = new HashMap<String, String>();
        if (invalidApiKey != null) {
            headers.put("X-Api-Key", invalidApiKey);
        }

        given()
            .port(port)
            .when()
            .headers(headers)
            .post("/wallet-status-list/synchronization")
            .then()
            .statusCode(HttpStatus.UNAUTHORIZED.value());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalid-value"})
    void missingOrInvalidApiKeyOnRestart(@Nullable String invalidApiKey) {
        var headers = new HashMap<String, String>();
        if (invalidApiKey != null) {
            headers.put("X-Api-Key", invalidApiKey);
        }

        given()
            .port(port)
            .when()
            .headers(headers)
            .post("/wallet-status-list/synchronization/{runID}", 15)
            .then()
            .statusCode(HttpStatus.UNAUTHORIZED.value());
    }

    @Test
    void invalidRunIDFormat() {
        given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .post("/wallet-status-list/synchronization/{runID}", "runID")
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void unknownRunID() {
        var errorResponse = given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .post("/wallet-status-list/synchronization/{runID}", Integer.MAX_VALUE)
            .then()
            .statusCode(HttpStatus.NOT_FOUND.value())
            .extract().body().as(ErrorResponseDTO.class);

        assertThat(errorResponse.getError()).isEqualTo("Job execution not found");
    }

    @Test
    void jobNotEligibleForRestart() {
        var response = given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .post("/wallet-status-list/synchronization")
            .then()
            .statusCode(HttpStatus.CREATED.value())
            .extract().body().as(SyncResponseDTO.class);

        verifyExitStatus(response.getVerificationRunID(), ExitStatus.COMPLETED);

        // --- restart ---

        var errorResponse = given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .post("/wallet-status-list/synchronization/{runID}", response.getVerificationRunID())
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .extract().body().as(ErrorResponseDTO.class);

        assertThat(errorResponse.getError()).isEqualTo("Could not restart job");
    }

    private void verifyExitStatus(Long verificationRunID, ExitStatus expectedStatus) {
        var runIDParameters = new JobParametersBuilder()
            .addJobParameter(VerificationExecutionContextKeys.RUN_ID_KEY, verificationRunID, Long.class)
            .toJobParameters();
        var lastJobExecution = jobRepository.getLastJobExecution("walletInstanceVerificationJob", runIDParameters);
        assertThat(lastJobExecution)
            .isNotNull()
            .extracting(JobExecution::getExitStatus)
            .extracting(ExitStatus::getExitCode)
            .isEqualTo(expectedStatus.getExitCode());
    }
}
