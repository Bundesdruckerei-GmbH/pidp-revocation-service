/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.shared.retry;

import org.junit.jupiter.api.Test;
import org.springframework.util.backoff.BackOffExecution;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SequenceBackOffTest {

    @Test
    void shouldEmitConfiguredDelaysInOrder() {
        // Given
        var backOff = new SequenceBackOff(List.of(
            Duration.ofSeconds(1),
            Duration.ofSeconds(5),
            Duration.ofSeconds(15)
        ));

        // When
        var execution = backOff.start();

        // Then
        assertThat(execution.nextBackOff()).isEqualTo(1_000L);
        assertThat(execution.nextBackOff()).isEqualTo(5_000L);
        assertThat(execution.nextBackOff()).isEqualTo(15_000L);
    }

    @Test
    void shouldStopOnceSequenceIsExhausted() {
        // Given
        var backOff = new SequenceBackOff(List.of(Duration.ofMillis(10), Duration.ofMillis(20)));
        var execution = backOff.start();

        // When
        execution.nextBackOff();
        execution.nextBackOff();
        var third = execution.nextBackOff();
        var fourth = execution.nextBackOff();

        // Then
        assertThat(third).isEqualTo(BackOffExecution.STOP);
        assertThat(fourth).isEqualTo(BackOffExecution.STOP);
    }

    @Test
    void shouldStartFreshForEachExecution() {
        // Given
        var backOff = new SequenceBackOff(List.of(Duration.ofMillis(100), Duration.ofMillis(200)));

        // When
        var first = backOff.start();
        var second = backOff.start();

        // Then
        assertThat(first.nextBackOff()).isEqualTo(100L);
        assertThat(second.nextBackOff()).isEqualTo(100L);
        assertThat(first.nextBackOff()).isEqualTo(200L);
        assertThat(second.nextBackOff()).isEqualTo(200L);
    }

    @Test
    void shouldStopImmediatelyForEmptySequence() {
        // Given
        var backOff = new SequenceBackOff(List.of());
        var execution = backOff.start();

        // When
        var first = execution.nextBackOff();

        // Then
        assertThat(first).isEqualTo(BackOffExecution.STOP);
    }
}
