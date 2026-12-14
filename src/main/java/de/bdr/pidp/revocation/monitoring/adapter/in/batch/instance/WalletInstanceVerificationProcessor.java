/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessedWalletStatusListTokenEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefEntity;
import de.bdr.pidp.revocation.monitoring.app.service.WalletInstanceVerificationService;
import de.bdr.pidp.revocation.shared.domain.RecoverableException;
import de.bdr.pidp.revocation.shared.util.ExceptionDetailFormatter;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.batch.core.scope.context.StepSynchronizationManager;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class WalletInstanceVerificationProcessor implements ItemProcessor<StatusListRefEntity, ProcessedWalletStatusListTokenEntity> {

    private final WalletInstanceVerificationService walletInstanceVerificationService;

    public WalletInstanceVerificationProcessor(WalletInstanceVerificationService walletInstanceVerificationService) {
        this.walletInstanceVerificationService = walletInstanceVerificationService;
    }

    @Override
    public @Nullable ProcessedWalletStatusListTokenEntity process(StatusListRefEntity item) {
        if (item.isSuspended()) {
            return null;
        }

        var statusListURI = item.getUri();
        var runID = getVerificationRunID();

        try {
            var revokedIndices = walletInstanceVerificationService.fetchRevokedIndices(statusListURI);

            if (!revokedIndices.isEmpty()) {
                walletInstanceVerificationService.revokeWalletInstances(statusListURI, revokedIndices, runID);
            }

            return ProcessedWalletStatusListTokenEntity.success(runID.toString(), item, revokedIndices.toArray(new Integer[0]));

        } catch (RecoverableException e) {
            throw e;
        } catch (RuntimeException e) {
            item.suspend();
            markSuspensionOccurred();

            var errorDetail = ExceptionDetailFormatter.format(e);
            log.atError()
                .addKeyValue(BatchLogContext.EventCode.KEY, BatchLogContext.EventCode.EVENT_STATUS_LIST_SUSPENDED)
                .addKeyValue("status_list_uri", statusListURI.toString())
                .addKeyValue("error_detail", errorDetail)
                .setMessage("Status list reference suspended due to unrecoverable error")
                .setCause(e)
                .log();

            return ProcessedWalletStatusListTokenEntity.error(runID.toString(), item, errorDetail);
        }
    }

    private Long getVerificationRunID() {
        var runID = currentStepExecution().getJobParameters().getLong(VerificationExecutionContextKeys.RUN_ID_KEY);
        if (runID == null) {
            throw new IllegalStateException("No job run id available");
        }
        return runID;
    }

    private void markSuspensionOccurred() {
        currentStepExecution().getExecutionContext()
            .put(VerificationExecutionContextKeys.SUSPENSIONS_OCCURRED_KEY, true);
    }

    private StepExecution currentStepExecution() {
        var ctx = StepSynchronizationManager.getContext();
        if (ctx == null) {
            throw new IllegalStateException("No current context available");
        }
        return ctx.getStepExecution();
    }
}
