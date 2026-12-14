/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.shared.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ExceptionDetailFormatterTest {

    @Test
    void shouldFormatExceptionWithoutCause() {
        // Given
        var exception = new RuntimeException("top message");

        // When
        var result = ExceptionDetailFormatter.format(exception);

        // Then
        assertThat(result).isEqualTo("RuntimeException: top message");
    }

    @Test
    void shouldIncludeSingleCause() {
        // Given
        var exception = new RuntimeException("top", new IllegalArgumentException("bad arg"));

        // When
        var result = ExceptionDetailFormatter.format(exception);

        // Then
        assertThat(result).isEqualTo(
            "RuntimeException: top | Caused by: IllegalArgumentException: bad arg");
    }

    @Test
    void shouldIncludeFullCauseChain() {
        // Given
        var exception = new RuntimeException("level 0",
            new RuntimeException("level 1",
                new RuntimeException("level 2",
                    new RuntimeException("level 3"))));

        // When
        var result = ExceptionDetailFormatter.format(exception);

        // Then
        assertThat(result).isEqualTo(
            "RuntimeException: level 0"
                + " | Caused by: RuntimeException: level 1"
                + " | Caused by: RuntimeException: level 2"
                + " | Caused by: RuntimeException: level 3");
    }

    @Test
    void shouldStopAtMaxCauseDepth() {
        // Given
        var current = (Throwable) new RuntimeException("cause 12");
        for (int i = 11; i >= 1; i--) {
            current = new RuntimeException("cause " + i, current);
        }
        var exception = new RuntimeException("top", current);

        // When
        var result = ExceptionDetailFormatter.format(exception);

        // Then
        assertThat(result).contains(" | Caused by: RuntimeException: cause 10")
            .doesNotContain("cause 11")
            .doesNotContain("cause 12");
    }

    @Test
    void shouldHandleNullMessages() {
        // Given
        var exception = new RuntimeException(null, new IllegalStateException((Throwable) null));

        // When
        var result = ExceptionDetailFormatter.format(exception);

        // Then
        assertThat(result).isEqualTo("RuntimeException: null | Caused by: IllegalStateException: null");
    }

    @Test
    void shouldHandleCircularCauseChainWithoutStackOverflow() {
        // Given
        var root = new RuntimeException("root");
        var child = new RuntimeException("child", root);
        root.initCause(child);

        // When
        var result = ExceptionDetailFormatter.format(root);

        // Then does not overflow the stack
        assertThat(result).startsWith("RuntimeException: root");
    }
}
