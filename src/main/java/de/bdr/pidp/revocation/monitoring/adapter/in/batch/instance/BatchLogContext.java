/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
class BatchLogContext {

    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    static class EventCode {
        static final String KEY = "event_code";

        static final String EVENT_WALLET_INSTANCE_VERIFICATION_JOB_FAILED = "CHAIN_REVOCATION_BATCH_JOB_FAILED";
        static final String EVENT_STATUS_LIST_FETCH_FAILED = "CHAIN_REVOCATION_STATUS_LIST_FETCH_FAILED";
        static final String EVENT_STATUS_LIST_SUSPENDED = "CHAIN_REVOCATION_STATUS_LIST_SUSPENDED";
    }

    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    static class RunID {
        static final String KEY = "verificationRunID";
    }
}
