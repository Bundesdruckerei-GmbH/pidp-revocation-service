/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.util.log;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.Predicate;

/**
 * Captures raw log events so tests can assert on the <em>message</em> and other parameters
 * independently of any console pattern.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class TestLogEvents {

    public static Capturer capture(String loggerName) {
        var factory = LoggerFactory.getILoggerFactory();
        if (!(factory instanceof LoggerContext loggerContext)) {
            throw new IllegalStateException("Expected logback's LoggerContext to capture log events, but found: "
                + factory.getClass().getName());
        }
        var logger = loggerContext.getLogger(loggerName);
        var appender = new ListAppender<ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        return new Capturer(logger, appender);
    }

    public static Capturer capture(Class<?> clazz) {
        return capture(clazz.getName());
    }

    public static Predicate<ILoggingEvent> hasMDCProperty(String key, String value) {
        return e -> value.equals(e.getMDCPropertyMap().get(key));
    }

    public static Predicate<ILoggingEvent> hasMDCProperty(String key) {
        return e -> e.getMDCPropertyMap().get(key) != null;
    }

    public static Predicate<ILoggingEvent> hasKeyValuePair(String key, String value) {
        return e -> e.getKeyValuePairs() != null &&
            e.getKeyValuePairs().stream().anyMatch(pair -> key.equals(pair.key) && value.equals(pair.value));
    }

    public static Predicate<ILoggingEvent> hasKeyValuePair(String key) {
        return e -> e.getKeyValuePairs() != null &&
            e.getKeyValuePairs().stream().anyMatch(pair -> key.equals(pair.key));
    }

    public static final class Capturer implements AutoCloseable {
        private final Logger logger;
        private final ListAppender<ILoggingEvent> appender;

        Capturer(Logger logger, ListAppender<ILoggingEvent> appender) {
            this.logger = logger;
            this.appender = appender;
        }

        public List<ILoggingEvent> events() {
            return appender.list;
        }

        @Override
        public void close() {
            appender.stop();
            logger.detachAppender(appender);
        }
    }
}
