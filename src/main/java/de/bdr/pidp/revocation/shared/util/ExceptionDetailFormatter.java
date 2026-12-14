/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.shared.util;

public final class ExceptionDetailFormatter {

    private static final int MAX_CAUSE_DEPTH = 10;

    private ExceptionDetailFormatter() {
    }

    /**
     * Formats an exception together with its cause chain into a single readable string, e.g.
     * {@code MyException: msg | Caused by: RootException: root msg}.
     */
    public static String format(Exception e) {
        var sb = new StringBuilder();
        sb.append(e.getClass().getSimpleName()).append(": ").append(e.getMessage());

        var cause = e.getCause();
        var depth = 0;
        while (cause != null && depth < MAX_CAUSE_DEPTH) {
            sb.append(" | Caused by: ")
                .append(cause.getClass().getSimpleName())
                .append(": ")
                .append(cause.getMessage());
            cause = cause.getCause();
            depth++;
        }
        return sb.toString();
    }
}
