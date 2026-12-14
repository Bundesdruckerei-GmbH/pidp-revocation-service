/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;

@Slf4j
public class ErrorLogJobExecutionListener implements JobExecutionListener {

    private final String runIDParameter;

    public ErrorLogJobExecutionListener(String runIDParameter) {
        this.runIDParameter = runIDParameter;
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        if (jobExecution.getExitStatus().getExitCode().equals(ExitStatus.FAILED.getExitCode())) {
            var runID = jobExecution.getJobParameters().getLong(runIDParameter);
            log.atError()
                .addKeyValue(BatchLogContext.RunID.KEY, String.valueOf(runID))
                .addKeyValue(BatchLogContext.EventCode.KEY, BatchLogContext.EventCode.EVENT_WALLET_INSTANCE_VERIFICATION_JOB_FAILED)
                .setMessage("Job finished unsuccessful")
                .log();
        }
    }
}
