/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessedWalletStatusListTokenEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessedWalletStatusListTokenRepository;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessingStatus;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefRepository;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefStatus;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.WalletInstanceStatusRefEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.WalletInstanceStatusRefRepository;
import de.bdr.pidp.revocation.monitoring.app.service.WalletInstanceVerificationService;
import de.bdr.pidp.revocation.shared.domain.RecoverableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.FatalStepExecutionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@Isolated
@SpringBootTest(properties = "logging.structured.format.console=logstash")
@ExtendWith(OutputCaptureExtension.class)
@Disabled("CapuredOutput + Isolated + 'mvnw verify' doesn't work together with spring boot 4.2.0")
class WalletInstanceVerificationBatchIT {

    @Autowired
    private JobOperator jobOperator;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private Job walletInstanceVerificationJob;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoSpyBean
    private WalletInstanceVerificationService walletInstanceVerificationService;

    @Autowired
    private StatusListRefRepository statusListRefRepository;

    @Autowired
    private WalletInstanceStatusRefRepository walletInstanceStatusRefRepository;

    @Autowired
    private ProcessedWalletStatusListTokenRepository processedWalletStatusListTokenRepository;

    @Value("${revocation.monitoring.status-list-batch.size}")
    private int batchSize;

    private List<StatusListRefEntity> statusListRefEntities;
    private List<WalletInstanceStatusRefEntity> walletInstanceStatusRefEntities;

    private int numberOfGeneratedStatusListEntities;

    @BeforeEach
    void setUp() {
        numberOfGeneratedStatusListEntities = batchSize * 2;
        var entities = IntStream.range(0, numberOfGeneratedStatusListEntities).mapToObj(_ -> new StatusListRefEntity(URI.create("http://bdr.de/" + UUID.randomUUID()))).toList();
        statusListRefEntities = statusListRefRepository.saveAll(entities);
        var exp = Instant.now().plusSeconds(3600L);
        var wiEntities = statusListRefEntities.stream().map(e -> new WalletInstanceStatusRefEntity(UUID.randomUUID().toString(), 3, e, exp)).toList();
        walletInstanceStatusRefEntities = walletInstanceStatusRefRepository.saveAll(wiEntities);
    }

    @AfterEach
    void tearDown() {
        // Do not annotate class with @Transactional, batch job requires to be started without outer transaction
        var ts = transactionManager.getTransaction(null);
        processedWalletStatusListTokenRepository.deleteAllByStatusListRefEntityIn(statusListRefEntities);
        walletInstanceStatusRefRepository.deleteAll(walletInstanceStatusRefEntities);
        statusListRefRepository.deleteAll(statusListRefEntities);
        transactionManager.commit(ts);
    }

    @Test
    void success() throws JobInstanceAlreadyCompleteException, InvalidJobParametersException, JobExecutionAlreadyRunningException, JobRestartException {
        // given
        Set<Integer> revokedIndices = Set.of(1, 2, 3, 5, 8);
        doReturn(revokedIndices).when(walletInstanceVerificationService).fetchRevokedIndices(any());

        // when
        var exec = jobOperator.start(walletInstanceVerificationJob, new JobParameters());

        // then
        assertThat(exec.getExitStatus()).isEqualTo(ExitStatus.COMPLETED);
        var runID = exec.getJobParameters().getLong(VerificationExecutionContextKeys.RUN_ID_KEY);
        assertThat(runID).isNotNull();
        var proc = processedWalletStatusListTokenRepository.findAll().stream()
            .filter(e -> e.getVerificationRunID().equals(runID.toString()))
            .toList();
        assertThat(proc).hasSizeGreaterThanOrEqualTo(numberOfGeneratedStatusListEntities);
        assertThat(proc.getFirst())
            .extracting(ProcessedWalletStatusListTokenEntity::getRevokedIndexes)
            .usingRecursiveComparison()
            .ignoringCollectionOrder()
            .isEqualTo(revokedIndices.toArray());
        verify(walletInstanceVerificationService, atLeast(1)).revokeWalletInstances(any(), eq(revokedIndices), eq(runID));
    }

    @Test
    void successAfterAutomaticRetry() throws JobInstanceAlreadyCompleteException, InvalidJobParametersException, JobExecutionAlreadyRunningException, JobRestartException {
        // given
        Set<Integer> revokedIndices = Set.of(1, 2, 3, 5, 8);
        doReturn(revokedIndices).when(walletInstanceVerificationService).fetchRevokedIndices(any());
        var failing = statusListRefEntities.getLast();
        doThrow(new RecoverableException("Service unavailable") {})
            .doThrow(new RecoverableException("Service still unavailable") {})
            .doReturn(revokedIndices)
            .when(walletInstanceVerificationService).fetchRevokedIndices(failing.getUri());

        // when
        var exec = jobOperator.start(walletInstanceVerificationJob, new JobParameters());

        // then
        assertThat(exec.getExitStatus()).isEqualTo(ExitStatus.COMPLETED);
        verify(walletInstanceVerificationService, times(3)).fetchRevokedIndices(failing.getUri());
    }

    @Test
    void chunkFailedAndJobIsRestarted(CapturedOutput output) throws JobInstanceAlreadyCompleteException, InvalidJobParametersException, JobExecutionAlreadyRunningException, JobRestartException {
        // given
        Set<Integer> revokedIndices = Set.of(1, 2, 3, 5, 8);
        doReturn(revokedIndices).when(walletInstanceVerificationService).fetchRevokedIndices(any());
        var failing = statusListRefEntities.getLast();
        doThrow(new RecoverableException("Service unavailable", new RuntimeException()) {})
            .when(walletInstanceVerificationService).fetchRevokedIndices(failing.getUri());

        // when
        var exec = jobOperator.start(walletInstanceVerificationJob, new JobParameters());

        // then
        assertThat(exec.getExitStatus().getExitCode()).isEqualTo(ExitStatus.FAILED.getExitCode());
        assertThat(exec.getAllFailureExceptions()).hasSize(1)
            .first().isInstanceOf(FatalStepExecutionException.class)
            .extracting(Throwable::getCause).isNotNull();
        assertThat(exec.getStepExecutions()).hasSize(1).first().satisfies(se -> {
            assertThat(se.getRollbackCount()).isEqualTo(1L);
            assertThat(se.getCommitCount()).isGreaterThanOrEqualTo(1L);
            assertThat(se.getStatus()).isEqualTo(BatchStatus.FAILED);
        });
        assertThat(output.getOut().split("\n"))
            .anySatisfy(logLine ->
                assertThat(logLine)
                    .containsPattern("\"message\":\\s?\"Job finished unsuccessful\"")
                    .containsPattern("\"verificationRunID\":\\s?\"\\d+\"")
                    .containsPattern("\"event_code\":\\s?\"CHAIN_REVOCATION_BATCH_JOB_FAILED\"")
            )
            .anySatisfy(logLine ->
                assertThat(logLine)
                    .containsPattern("\"message\":\\s?\"Could not fetch status list\"")
                    .containsPattern("\"verificationRunID\":\\s?\"\\d+\"")
                    .containsPattern("\"event_code\":\\s?\"CHAIN_REVOCATION_STATUS_LIST_FETCH_FAILED\"")
                    .containsPattern("\"status_list_uri\":\\s?\"[^\"\\n\\s]+\"")
            );

        // prepare restart
        var verificationRunID = getVerificationRunID(exec);
        var runIDParameters = new JobParametersBuilder()
            .addJobParameter(VerificationExecutionContextKeys.RUN_ID_KEY, verificationRunID, Long.class)
            .toJobParameters();
        var lastJobExecution = jobRepository.getLastJobExecution("walletInstanceVerificationJob", runIDParameters);

        // given
        doReturn(revokedIndices).when(walletInstanceVerificationService).fetchRevokedIndices(any());

        // when
        var execRe = jobOperator.restart(Objects.requireNonNull(lastJobExecution));

        // then
        assertThat(execRe.getExitStatus()).isEqualTo(ExitStatus.COMPLETED);
        assertThat(execRe.getJobInstance()).isEqualTo(exec.getJobInstance());
        assertThat(execRe.getStepExecutions()).hasSize(1).first().satisfies(se ->
            assertThat(se.getStatus()).isEqualTo(BatchStatus.COMPLETED));
    }

    @Test
    void unrecoverableErrorSuspendsReferenceAndFailsJob(CapturedOutput output) throws JobInstanceAlreadyCompleteException, InvalidJobParametersException, JobExecutionAlreadyRunningException, JobRestartException {
        // given: one reference throws an unrecoverable error, the rest succeed
        Set<Integer> revokedIndices = Set.of(1, 2, 3, 5, 8);
        doReturn(revokedIndices).when(walletInstanceVerificationService).fetchRevokedIndices(any());
        var failing = statusListRefEntities.get(1);
        doThrow(new RuntimeException("Signature invalid"))
            .when(walletInstanceVerificationService).fetchRevokedIndices(failing.getUri());

        // when
        var exec = jobOperator.start(walletInstanceVerificationJob, new JobParameters());

        // then
        // job FAILED due to suspension
        assertThat(exec.getExitStatus().getExitCode()).isEqualTo(ExitStatus.FAILED.getExitCode());
        assertThat(exec.getStatus()).isEqualTo(BatchStatus.FAILED);

        // reference is suspended in DB
        var suspended = statusListRefRepository.findById(failing.getId()).orElseThrow();
        assertThat(suspended.getStatus()).isEqualTo(StatusListRefStatus.SUSPENDED);

        // processed token persisted with error detail
        var processedErrorTokens = processedWalletStatusListTokenRepository.findAll().stream()
            .filter(p -> p.getStatusListRefEntity().getId().equals(failing.getId()))
            .toList();
        assertThat(processedErrorTokens).hasSize(1)
            .first()
            .satisfies(t -> {
                assertThat(t.getProcessingStatus()).isEqualTo(ProcessingStatus.ERROR);
                assertThat(t.getErrorDetail()).isNotNull().isEqualTo("RuntimeException: Signature invalid");
            });

        // structured log with suspension event code
        assertThat(output.getOut().split("\n"))
            .anySatisfy(logLine ->
                assertThat(logLine)
                    .containsPattern("\"message\":\\s?\"Status list reference suspended due to unrecoverable error\"")
                    .containsPattern("\"verificationRunID\":\\s?\"\\d+\"")
                    .containsPattern("\"event_code\":\\s?\"CHAIN_REVOCATION_STATUS_LIST_SUSPENDED\"")
                    .containsPattern("\"status_list_uri\":\\s?\"[^\"\\n\\s]+\"")
                    .containsPattern("\"error_detail\":\\s?\"[^\"\\n]+\"")
            );
    }

    private Long getVerificationRunID(JobExecution jobExecution) {
        return Objects.requireNonNull(jobExecution.getJobParameters().getLong(VerificationExecutionContextKeys.RUN_ID_KEY));
    }
}
