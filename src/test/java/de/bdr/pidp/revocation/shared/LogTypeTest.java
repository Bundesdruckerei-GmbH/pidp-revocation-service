/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.shared;

import de.bdr.pidp.revocation.util.log.LogEvents;
import de.bdr.pidp.revocation.util.log.TestLogEvents;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

@Slf4j
@Isolated
@LogEvents(LogTypeTest.class)
class LogTypeTest {

    @ParameterizedTest
    @EnumSource(LogType.Value.class)
    void logWithLogType(LogType.Value logType, TestLogEvents.Capturer capturer) {
        try (var _ = LogType.mdcContext(logType)) {
            log.info("log type test");
        }
        log.info("log type test");

        assertThat(capturer.events())
            .hasSize(2)
            .allSatisfy(e -> assertThat(e.getFormattedMessage()).isEqualTo("log type test"))
            .filteredOn(TestLogEvents.hasMDCProperty(LogType.MDC_KEY, logType.getName()))
            .hasSize(1);
    }
}
