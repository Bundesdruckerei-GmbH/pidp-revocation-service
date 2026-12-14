/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.trust;

class TrustAnchorInitException extends RuntimeException {
    TrustAnchorInitException(String message, Throwable cause) {
        super(message, cause);
    }
}
