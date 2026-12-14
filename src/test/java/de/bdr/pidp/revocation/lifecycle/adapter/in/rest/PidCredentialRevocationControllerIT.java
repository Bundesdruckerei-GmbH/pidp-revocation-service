/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.in.rest;

import de.bdr.pidp.revocation.lifecycle.app.domain.RevokeAllInfo;
import de.bdr.pidp.revocation.lifecycle.app.service.RevokeAllService;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"revocation.api-keys.internal.port=8083"})
class PidCredentialRevocationControllerIT {

    private static final String IDENTITY = "P00470011";

    @Value("${revocation.api-keys.internal.port}")
    private int port;

    @Value("${revocation.api-keys.internal.api-key}")
    private String apiKey;

    @MockitoBean
    private RevokeAllService revokeAllService;

    @ParameterizedTest
    @EmptySource
    @ValueSource(strings = {"invalid-value"})
    void shouldFailWithMissingOrInvalidApiKey(@Nullable String invalidApiKey) {
        given()
            .port(port)
            .when()
            .header("X-Api-Key", invalidApiKey)
            .header("identity", IDENTITY)
            .contentType("application/json")
            .queryParam("revoke-pmts", false)
            .post("/pid-credential/revocation")
            .then()
            .statusCode(HttpStatus.UNAUTHORIZED.value());
    }

    @Test
    void shouldFailWithEmptyIdentity() {
        given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .header("identity", " \t ")
            .contentType("application/json")
            .queryParam("revoke-pmts", false)
            .post("/pid-credential/revocation")
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value());
    }

    @ParameterizedTest
    @EmptySource
    @ValueSource(strings = {"invalid-value"})
    void shouldFailWithInvalidQueryParam(@Nullable String invalidParam) {
        given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .header("identity", IDENTITY)
            .contentType("application/json")
            .queryParam("revoke-pmts", invalidParam)
            .post("/pid-credential/revocation")
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void shouldFailWithMissingQueryParam() {
        given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .header("identity", IDENTITY)
            .contentType("application/json")
            .post("/pid-credential/revocation")
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void shouldFailWhenRevocationAlreadyStarted() throws InterruptedException {
        var startLatch = new CountDownLatch(1);
        var finishLatch = new CountDownLatch(1);

        doAnswer(_ -> {
            startLatch.countDown();

            if (!finishLatch.await(10, TimeUnit.SECONDS)) {
                throw new RuntimeException("Test timed out waiting for finishLatch");
            }
            return new RevokeAllInfo(1, 1);
        }).when(revokeAllService).revokeAll(true);

        // 1. call
        given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .header("identity", IDENTITY)
            .contentType("application/json")
            .queryParam("revoke-pmts", true)
            .post("/pid-credential/revocation")
            .then()
            .statusCode(HttpStatus.ACCEPTED.value());

        startLatch.await(10, TimeUnit.SECONDS);
        // 2. call
        given()
            .port(port)
            .when()
            .header("X-Api-Key", apiKey)
            .header("identity", IDENTITY)
            .contentType("application/json")
            .queryParam("revoke-pmts", true)
            .post("/pid-credential/revocation")
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body("error", equalTo("Revocation already started"));

        finishLatch.countDown();
    }
}
