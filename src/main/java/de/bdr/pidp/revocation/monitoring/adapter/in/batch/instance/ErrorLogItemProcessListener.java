/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.ProcessedWalletStatusListTokenEntity;
import de.bdr.pidp.revocation.monitoring.adapter.out.persistence.StatusListRefEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.listener.ItemProcessListener;

/**
 * Logs processing errors that propagate out of the processor (i.e. recoverable errors).
 */
@Slf4j
public class ErrorLogItemProcessListener implements ItemProcessListener<StatusListRefEntity, ProcessedWalletStatusListTokenEntity> {

    @Override
    public void onProcessError(StatusListRefEntity item, Exception e) {
        log.atError()
            .addKeyValue(BatchLogContext.EventCode.KEY, BatchLogContext.EventCode.EVENT_STATUS_LIST_FETCH_FAILED)
            .addKeyValue("status_list_uri", item.getUri().toString())
            .setMessage("Could not fetch status list")
            .setCause(e)
            .log();
    }
}
