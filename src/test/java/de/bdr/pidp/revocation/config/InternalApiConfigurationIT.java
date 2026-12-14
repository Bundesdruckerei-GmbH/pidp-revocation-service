/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"revocation.api-keys.internal.port=8081"})
class InternalApiConfigurationITest {

    @LocalServerPort
    private int localServerPort;

    @Value("${revocation.api-keys.internal.port}")
    private int internalApiPort;

    @Test
    void shouldBeAccessibleOnDefaultPort() {
        assertDoesNotThrow(() -> checkPortOpen(localServerPort),
            "Default server port should be open");
    }

    @Test
    void shouldBeAccessibleOnInternalApiPortIfConfigured() {
        if (internalApiPort != localServerPort) {
            assertDoesNotThrow(() -> checkPortOpen(internalApiPort),
                "Internal API port should be open when configured differently from default port");
        }
    }

    private void checkPortOpen(int port) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("localhost", port), 500);
        }
    }
}
