/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.http;

class StatusListInvalidException extends RuntimeException {
    public StatusListInvalidException(String message) {
        super(message);
    }

    public StatusListInvalidException(String message, Throwable cause) {
        super(message, cause);
    }
}
