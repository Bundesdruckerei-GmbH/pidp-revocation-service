/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessingStatus;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefStatus;
import de.bdr.pidp.revocation.monitoring.app.service.WalletInstanceVerificationService;
import de.bdr.pidp.revocation.shared.domain.RecoverableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.scope.context.StepSynchronizationManager;
import org.springframework.batch.core.step.StepExecution;

import java.net.URI;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WalletInstanceVerificationProcessorTest {

    private static final Long RUN_ID = 42L;

    private WalletInstanceVerificationService walletInstanceVerificationService;
    private WalletInstanceVerificationProcessor processor;
    private StepExecution stepExecution;

    @BeforeEach
    void setUp() {
        walletInstanceVerificationService = mock(WalletInstanceVerificationService.class);
        processor = new WalletInstanceVerificationProcessor(walletInstanceVerificationService);

        var jobInstance = new JobInstance(1L, "some instance");
        var jobParameters = new JobParametersBuilder()
            .addJobParameter(VerificationExecutionContextKeys.RUN_ID_KEY, RUN_ID, Long.class)
            .toJobParameters();
        var jobExecution = new JobExecution(1L, jobInstance, jobParameters);
        stepExecution = new StepExecution(1L, "testStep", jobExecution);
        StepSynchronizationManager.register(stepExecution);
    }

    @AfterEach
    void tearDown() {
        StepSynchronizationManager.close();
    }

    @Test
    void success_returnsSuccessTokenAndPublishesRevocations() {
        var entity = new StatusListRefEntity(URI.create("http://bdr.de/sl1"));
        entity.setId(1L);
        Set<Integer> revoked = Set.of(1, 2, 3);
        when(walletInstanceVerificationService.fetchRevokedIndices(any())).thenReturn(revoked);

        var result = processor.process(entity);

        assertThat(result).isNotNull();
        assertThat(result.getProcessingStatus()).isEqualTo(ProcessingStatus.SUCCESS);
        assertThat(result.getVerificationRunID()).isEqualTo(RUN_ID.toString());
        assertThat(result.getRevokedIndexes()).containsExactlyInAnyOrder(1, 2, 3);
        assertThat(result.getErrorDetail()).isNull();
        verify(walletInstanceVerificationService).revokeWalletInstances(any(), eq(revoked), eq(RUN_ID));
        assertThat(suspensionFlagSet()).isFalse();
    }

    @Test
    void success_noRevokedIndices_doesNotPublishRevocations() {
        var entity = new StatusListRefEntity(URI.create("http://bdr.de/sl1"));
        entity.setId(1L);
        when(walletInstanceVerificationService.fetchRevokedIndices(any())).thenReturn(Set.of());

        var result = processor.process(entity);

        assertThat(result).isNotNull();
        assertThat(result.getProcessingStatus()).isEqualTo(ProcessingStatus.SUCCESS);
        assertThat(result.getRevokedIndexes()).isEmpty();
        verify(walletInstanceVerificationService, never()).revokeWalletInstances(any(), any(), anyLong());
    }

    @Test
    void unrecoverableError_suspendsReferenceAndReturnsErrorToken() {
        var entity = new StatusListRefEntity(URI.create("http://bdr.de/sl2"));
        entity.setId(2L);
        when(walletInstanceVerificationService.fetchRevokedIndices(any()))
            .thenThrow(new RuntimeException("Signature validation failed"));

        var result = processor.process(entity);

        assertThat(entity.getStatus()).isEqualTo(StatusListRefStatus.SUSPENDED);
        assertThat(entity.isSuspended()).isTrue();
        assertThat(result).isNotNull();
        assertThat(result.getProcessingStatus()).isEqualTo(ProcessingStatus.ERROR);
        assertThat(result.getErrorDetail()).isEqualTo("RuntimeException: Signature validation failed");
        assertThat(result.getVerificationRunID()).isEqualTo(RUN_ID.toString());
        assertThat(result.getRevokedIndexes()).isNull();
        assertThat(suspensionFlagSet()).isTrue();
        verify(walletInstanceVerificationService, never()).revokeWalletInstances(any(), any(), anyLong());
    }

    @Test
    void recoverableError_isRethrownForRetry() {
        var entity = new StatusListRefEntity(URI.create("http://bdr.de/sl3"));
        entity.setId(3L);
        when(walletInstanceVerificationService.fetchRevokedIndices(any()))
            .thenThrow(new RecoverableException("HTTP 503", new RuntimeException("boom")) {});

        assertThatThrownBy(() -> processor.process(entity))
            .isInstanceOf(RecoverableException.class);
        assertThat(entity.getStatus()).isEqualTo(StatusListRefStatus.ACTIVE);
        assertThat(suspensionFlagSet()).isFalse();
    }

    private boolean suspensionFlagSet() {
        return Boolean.TRUE.equals(stepExecution.getExecutionContext()
            .get(VerificationExecutionContextKeys.SUSPENSIONS_OCCURRED_KEY, Boolean.class, false));
    }
}
