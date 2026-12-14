/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.shared.retry;

import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A {@link BackOff} that emits a fixed delay sequence (e.g. 1 s, 5 s, 15 s) in order
 * and returns {@link BackOffExecution#STOP} once the sequence is exhausted.
 */
public class SequenceBackOff implements BackOff {

    private final Long[] intervals;

    public SequenceBackOff(List<Duration> delays) {
        this.intervals = delays.stream().map(Duration::toMillis).toArray(Long[]::new);
    }

    @Override
    public BackOffExecution start() {
        final AtomicInteger attempt = new AtomicInteger(0);
        return () -> {
            var current = attempt.getAndIncrement();
            if (current >= intervals.length) {
                return BackOffExecution.STOP;
            }
            return intervals[current];
        };
    }
}
