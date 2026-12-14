/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.in.rest;

import de.bdr.pidp.revocation.lifecycle.adapter.in.rest.api.PidCredentialInternalApi;
import de.bdr.pidp.revocation.lifecycle.adapter.in.rest.api.model.ErrorResponseDTO;
import de.bdr.pidp.revocation.lifecycle.app.service.RevokeAllService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.task.SimpleAsyncTaskExecutorBuilder;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

@RestController
@Slf4j
public class PidCredentialRevocationController implements PidCredentialInternalApi {

    private final RevokeAllService revokeAllService;
    private final AsyncTaskExecutor asyncTaskExecutor;

    private final AtomicBoolean isRunning = new AtomicBoolean(false);

    public PidCredentialRevocationController(RevokeAllService revokeAllService, SimpleAsyncTaskExecutorBuilder builder) {
        this.revokeAllService = revokeAllService;
        this.asyncTaskExecutor = builder.threadNamePrefix("revocation-").build();
    }

    @Override
    public String revokeAll(String identity, Boolean revokePmts) {
        log.info("Revocation of all PIDs started by '{}'", identity);
        if (identity.isBlank()) {
            throw new MissingIdentityException();
        }
        if (!isRunning.compareAndSet(false, true)) {
            throw new RevocationAlreadyStartedException();
        }
        asyncTaskExecutor.execute(() -> {
            try {
                var start = Instant.now();
                var response = revokeAllService.revokeAll(revokePmts);
                Duration duration = Duration.between(start, Instant.now());
                log.info("Revocation finished for {} PIDs and {} PMTs in {}", response.nrPIDs(), response.nrPMTs(), duration);
            } finally {
                isRunning.set(false);
            }
        });
        return "Revocation started by '%s'".formatted(identity);
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(RevocationAlreadyStartedException.class)
    ErrorResponseDTO revocationAlreadyStarted() {
        var response = new ErrorResponseDTO();
        response.error("Revocation already started");
        return response;
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MissingIdentityException.class)
    ErrorResponseDTO missingIdentity() {
        var response = new ErrorResponseDTO();
        response.error("Parameter identity must not be empty");
        return response;
    }

    private static class RevocationAlreadyStartedException extends RuntimeException {}

    private static class MissingIdentityException extends RuntimeException {}
}
