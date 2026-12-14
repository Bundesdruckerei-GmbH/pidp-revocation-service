/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;

public class SuspensionCheckJobExecutionListener implements JobExecutionListener {

    @Override
    public void afterJob(JobExecution jobExecution) {
        var stepExecutions = jobExecution.getStepExecutions();
        if (stepExecutions.isEmpty()) {
            return;
        }

        var stepSuspensions = stepExecutions.stream()
            .filter(se -> se
                .getExecutionContext()
                .get(VerificationExecutionContextKeys.SUSPENSIONS_OCCURRED_KEY, Boolean.class, false))
            .toList();

        if (!stepSuspensions.isEmpty()) {
            jobExecution.setExitStatus(ExitStatus.FAILED);
            jobExecution.setStatus(BatchStatus.FAILED);
        }
    }
}
