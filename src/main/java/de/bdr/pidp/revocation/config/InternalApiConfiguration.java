/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.catalina.connector.Connector;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Configuration;

import static org.springframework.boot.tomcat.TomcatWebServerFactory.DEFAULT_PROTOCOL;

@Configuration
@Slf4j
@NullMarked
public class InternalApiConfiguration implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {
    @Value("${server.port}")
    int defaultPort;

    @Value("${revocation.api-keys.internal.port}")
    int internalApiPort;

    @Override
    public void customize(TomcatServletWebServerFactory factory) {
        if (internalApiPort != defaultPort) {
            var connector = new Connector(DEFAULT_PROTOCOL);
            connector.setPort(internalApiPort);
            connector.setScheme("http");
            factory.addAdditionalConnectors(connector);
            log.info("Internal API port {} configured", internalApiPort);
        } else {
            log.warn("Internal API port equals default port: {}", internalApiPort);
        }
    }
}
