/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.util.log;

import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Test-scoped annotation that enables log-event capture for a given logger.
 *
 * <p>Usage: annotate the test method (or class) with {@code @LogEvents(SomeClass.class)} and
 * declare a {@code TestLogEvents.Capturer} parameter:
 * <pre>{@code
 * @Test
 * @LogEvents(MyService.class)
 * void emitsSecurityLog(TestLogEvents.Capturer capturer) {
 *     // ... exercise the code under test ...
 *     assertThat(capturer.events()).filteredOn(...).isNotNull();
 * }
 * }</pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@ExtendWith(LogEventsCaptureExtension.class)
public @interface LogEvents {

    Class<?> value();
}
