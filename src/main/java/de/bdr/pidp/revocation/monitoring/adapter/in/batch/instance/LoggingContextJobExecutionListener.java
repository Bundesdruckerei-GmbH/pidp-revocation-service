/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import org.slf4j.MDC;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;

class LoggingContextJobExecutionListener implements JobExecutionListener {

    private final String runIDParameter;

    LoggingContextJobExecutionListener(String runIDParameter) {
        this.runIDParameter = runIDParameter;
    }

    @Override
    public void beforeJob(JobExecution jobExecution) {
        MDC.put(BatchLogContext.RunID.KEY, String.valueOf(jobExecution.getJobParameters().getLong(runIDParameter)));
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        MDC.remove(BatchLogContext.RunID.KEY);
    }
}
