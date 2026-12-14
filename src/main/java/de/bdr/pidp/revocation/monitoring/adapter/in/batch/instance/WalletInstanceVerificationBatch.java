/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessedWalletStatusListTokenEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessedWalletStatusListTokenRepository;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefRepository;
import de.bdr.pidp.revocation.monitoring.config.StatusListBatchConfig;
import de.bdr.pidp.revocation.shared.domain.RecoverableException;
import de.bdr.pidp.revocation.shared.retry.SequenceBackOff;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.data.RepositoryItemReader;
import org.springframework.batch.infrastructure.item.data.RepositoryItemWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.Collections;

// Do NOT use @EnableBatchProcessing here, because it prevents parts of the autoconfiguration from Spring Boot
@Configuration
public class WalletInstanceVerificationBatch {

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final StatusListRefRepository statusListRefRepository;
    private final ProcessedWalletStatusListTokenRepository processedWalletStatusListTokenRepository;
    private final WalletInstanceVerificationProcessor walletInstanceVerificationProcessor;
    private final StatusListBatchConfig statusListBatchConfig;

    public WalletInstanceVerificationBatch(
        JobRepository jobRepository,
        PlatformTransactionManager transactionManager,
        StatusListRefRepository statusListRefRepository,
        ProcessedWalletStatusListTokenRepository processedWalletStatusListTokenRepository,
        WalletInstanceVerificationProcessor walletInstanceVerificationProcessor,
        StatusListBatchConfig statusListBatchConfig
    ) {
        this.jobRepository = jobRepository;
        this.transactionManager = transactionManager;
        this.statusListRefRepository = statusListRefRepository;
        this.processedWalletStatusListTokenRepository = processedWalletStatusListTokenRepository;
        this.walletInstanceVerificationProcessor = walletInstanceVerificationProcessor;
        this.statusListBatchConfig = statusListBatchConfig;
    }

    @Bean
    public Job walletInstanceVerificationJob() {
        var incrementer = new RunIdIncrementer();
        incrementer.setKey(VerificationExecutionContextKeys.RUN_ID_KEY);
        return new JobBuilder(jobRepository)
            .start(evaluateWalletStatusListsStep())
            .incrementer(incrementer)
            .listener(new SuspensionCheckJobExecutionListener())
            .listener(new ErrorLogJobExecutionListener(VerificationExecutionContextKeys.RUN_ID_KEY))
            .listener(new LoggingContextJobExecutionListener(VerificationExecutionContextKeys.RUN_ID_KEY))
            .build();
    }

    @Bean
    public Step evaluateWalletStatusListsStep() {
        var retryPolicy = RetryPolicy.builder()
            .backOff(new SequenceBackOff(statusListBatchConfig.backOff()))
            .includes(RecoverableException.class)
            .build();

        return new StepBuilder(jobRepository)
            .<StatusListRefEntity, ProcessedWalletStatusListTokenEntity>chunk(statusListBatchConfig.size())
            .reader(itemReader())
            .processor(walletInstanceVerificationProcessor)
            .writer(itemWriter())
            .transactionManager(transactionManager)
            .listener(new ErrorLogItemProcessListener())
            .faultTolerant()
            .retryPolicy(retryPolicy)
            .build();
    }

    @Bean
    public RepositoryItemReader<StatusListRefEntity> itemReader() {
        var reader = new RepositoryItemReader<StatusListRefEntity>(statusListRefRepository, Collections.singletonMap("id", Sort.Direction.ASC));
        reader.setMethodName("findAll");
        reader.setPageSize(statusListBatchConfig.size());
        return reader;
    }

    @Bean
    public ItemWriter<ProcessedWalletStatusListTokenEntity> itemWriter() {
        return new RepositoryItemWriter<>(processedWalletStatusListTokenRepository);
    }
}
