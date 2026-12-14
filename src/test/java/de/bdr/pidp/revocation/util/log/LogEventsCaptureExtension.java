/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.util.log;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;

import java.util.Optional;

final class LogEventsCaptureExtension implements BeforeEachCallback, AfterEachCallback, ParameterResolver {

    private static final ExtensionContext.Namespace NAMESPACE =
        ExtensionContext.Namespace.create(LogEventsCaptureExtension.class);
    private static final String CAPTURER_KEY = "capturer";

    @Override
    public void beforeEach(ExtensionContext context) {
        resolveLoggingTarget(context)
            .ifPresent(clazz -> context.getStore(NAMESPACE)
                .put(CAPTURER_KEY, TestLogEvents.capture(clazz)));
    }

    @Override
    public void afterEach(ExtensionContext context) {
        Optional.ofNullable(context.getStore(NAMESPACE).remove(CAPTURER_KEY, TestLogEvents.Capturer.class))
            .ifPresent(TestLogEvents.Capturer::close);
    }

    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
        return parameterContext.getParameter().getType() == TestLogEvents.Capturer.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
        var capturer = extensionContext.getStore(NAMESPACE).get(CAPTURER_KEY, TestLogEvents.Capturer.class);
        if (capturer == null) {
            throw new ParameterResolutionException(
                "A TestLogEvents.Capturer parameter requires the enclosing test method or class to be annotated with @LogEvents");
        }
        return capturer;
    }

    private static Optional<Class<?>> resolveLoggingTarget(ExtensionContext context) {
        var method = context.getTestMethod().orElse(null);
        if (method != null) {
            var methodAnnotation = method.getAnnotation(LogEvents.class);
            if (methodAnnotation != null) {
                return Optional.of(methodAnnotation.value());
            }
        }
        return context.getTestClass()
            .filter(clazz -> clazz.isAnnotationPresent(LogEvents.class))
            .map(clazz -> clazz.getAnnotation(LogEvents.class).value());
    }
}
