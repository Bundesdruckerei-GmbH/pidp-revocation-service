/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.http;

import de.bdr.pidp.revocation.shared.domain.RecoverableException;

class StatusListUnavailableException extends RecoverableException {
    public StatusListUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
