/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.rest;

import de.bdr.pidp.revocation.management.adapter.in.rest.api.WalletStatusListApi;
import de.bdr.pidp.revocation.management.adapter.in.rest.api.model.ErrorResponseDTO;
import de.bdr.pidp.revocation.management.adapter.in.rest.api.model.SyncResponseDTO;
import de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance.VerificationExecutionContextKeys;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@NullMarked
@RestController
public class WalletStatusListSynchronizationController implements WalletStatusListApi {

    private final JobOperator jobOperator;

    private final JobRepository jobRepository;

    private final Job verificationJob;

    private final String verificationJobName;

    public WalletStatusListSynchronizationController(JobOperator jobOperator, JobRepository jobRepository, Job verificationJob) {
        this.jobOperator = jobOperator;
        this.jobRepository = jobRepository;
        this.verificationJob = verificationJob;
        verificationJobName = verificationJob.getName();
    }

    @Override
    public SyncResponseDTO startWalletStatusListSync() {
        JobExecution exec = jobOperator.startNextInstance(verificationJob);

        var runID = exec.getJobParameters().getLong(VerificationExecutionContextKeys.RUN_ID_KEY);
        if (runID == null) {
            throw new IllegalStateException("Batch Job " + verificationJobName + "contained no verificationRunID");
        }
        return new SyncResponseDTO(runID);
    }

    @Override
    public void restartWalletStatusListSync(Long verificationRunID) {
        var runIDParameters = new JobParametersBuilder()
            .addJobParameter(VerificationExecutionContextKeys.RUN_ID_KEY, verificationRunID, Long.class)
            .toJobParameters();
        var lastJobExecution = jobRepository.getLastJobExecution(verificationJobName, runIDParameters);

        if (lastJobExecution == null) {
            throw new JobExecutionNotFoundException("The job execution for the verificationRunID " + verificationRunID + " could not be found");
        }

        try {
            jobOperator.restart(lastJobExecution);
        } catch (JobRestartException e) {
            throw new JobNotEligibleForRestartException(e.getMessage(), e);
        }
    }

    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(JobExecutionNotFoundException.class)
    ErrorResponseDTO jobExecutionNotFound(JobExecutionNotFoundException e) {
        var response = new ErrorResponseDTO();
        response.error("Job execution not found");
        if (e.getMessage() != null) {
            response.details(e.getMessage());
        }
        log.error(response.getError(), e);
        return response;
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(JobNotEligibleForRestartException.class)
    ErrorResponseDTO jobCouldNotBeRestarted(JobNotEligibleForRestartException e) {
        var response = new ErrorResponseDTO();
        response.error("Could not restart job");
        if (e.getMessage() != null) {
            response.details(e.getMessage());
        }
        log.error(response.getError(), e);
        return response;
    }
}
