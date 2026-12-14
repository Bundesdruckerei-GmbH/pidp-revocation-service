/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.batch.instance;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Execution context keys shared between batch step components
 * (processor, listeners) for the wallet instance verification job.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class VerificationExecutionContextKeys {

    public static final String RUN_ID_KEY = "run.id";
    public static final String SUSPENSIONS_OCCURRED_KEY = "suspensions.occurred";

}
