/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.in.rest;

public class JobExecutionNotFoundException extends RuntimeException {
    public JobExecutionNotFoundException(String message) {
        super(message);
    }
}
