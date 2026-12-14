/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.persistence;

import de.bdr.pidp.revocation.shared.domain.StatusListRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.byLessThan;

@SpringBootTest
@Transactional
@Isolated
class WalletInstanceStatusAdapterIT {

    @Autowired
    private WalletInstanceStatusAdapter walletInstanceStatusAdapter;

    @Autowired
    private StatusListRefRepository statusListRefRepository;

    @Autowired
    private WalletInstanceStatusRefRepository walletInstanceStatusRefRepository;

    private long initStatListCount;
    private long initWIStatCount;

    @BeforeEach
    void setUp() {
        initStatListCount = statusListRefRepository.count();
        initWIStatCount = walletInstanceStatusRefRepository.count();
    }

    @Test
    void shouldCreateNewStatusListReferenceOnSave() {
        // Given
        var walletInstanceReference = "81a01e456639120f1b0ea75fa2ee3989bb7400e5f171195ced3537f2485c15bb";
        URI uri = URI.create("https://bdr.de/test/WalletInstanceStatusAdapter");
        int index = 1;
        var exp = Instant.now().plusSeconds(3600L);
        var statusListRef = new StatusListRef(uri, index, exp);

        // When
        var walletInstanceRefResult = walletInstanceStatusAdapter.saveStatusListRef(statusListRef);

        // Then
        assertThat(walletInstanceRefResult).isEqualTo(walletInstanceReference);
        assertThat(statusListRefRepository.count()).isEqualTo(initStatListCount + 1);
        assertThat(walletInstanceStatusRefRepository.count()).isEqualTo(initWIStatCount + 1);

        var savedSLRef = statusListRefRepository.findByUri(uri);
        assertThat(savedSLRef).isPresent();

        var savedWISRef = walletInstanceStatusRefRepository.findByWalletInstanceReference(walletInstanceReference).orElseThrow();
        assertThat(savedWISRef.getStatusListIndex()).isEqualTo(index);
        assertThat(savedWISRef.getStatusListRefEntity()).isEqualTo(savedSLRef.get());
    }

    @Test
    void shouldReuseExistingStatusListReferenceOnSave() {
        // Given
        var walletInstanceReference1 = "81a01e456639120f1b0ea75fa2ee3989bb7400e5f171195ced3537f2485c15bb";
        var walletInstanceReference2 = "f62bd562b35d6e748cab5c77133290942fae03d98838dce0b3be821a28365024";
        URI uri = URI.create("https://bdr.de/test/WalletInstanceStatusAdapter");
        int index1 = 1;
        int index2 = 2;
        var exp = Instant.now().plusSeconds(3600L);
        var statusListRef1 = new StatusListRef(uri, index1, exp);
        var statusListRef2 = new StatusListRef(uri, index2, exp);

        // When
        var walletInstanceRefResult1 = walletInstanceStatusAdapter.saveStatusListRef(statusListRef1);
        var walletInstanceRefResult2 = walletInstanceStatusAdapter.saveStatusListRef(statusListRef2);

        // Then
        assertThat(walletInstanceRefResult1).isEqualTo(walletInstanceReference1);
        assertThat(walletInstanceRefResult2).isEqualTo(walletInstanceReference2);
        assertThat(statusListRefRepository.count()).isEqualTo(initStatListCount + 1);
        assertThat(walletInstanceStatusRefRepository.count()).isEqualTo(initWIStatCount + 2);

        var ref1 = walletInstanceStatusRefRepository.findByWalletInstanceReference(walletInstanceReference1).orElseThrow();
        var ref2 = walletInstanceStatusRefRepository.findByWalletInstanceReference(walletInstanceReference2).orElseThrow();

        assertThat(ref1.getStatusListRefEntity().getUri()).isEqualTo(uri);
        assertThat(ref2.getStatusListRefEntity().getUri()).isEqualTo(uri);
        assertThat(ref1.getStatusListIndex()).isEqualTo(index1);
        assertThat(ref2.getStatusListIndex()).isEqualTo(index2);
    }

    @Test
    void shouldNotUpdateExistingReferenceOnSave() {
        // Given
        var walletInstanceReference = "81a01e456639120f1b0ea75fa2ee3989bb7400e5f171195ced3537f2485c15bb";
        URI uri = URI.create("https://bdr.de/test/WalletInstanceStatusAdapter");
        int index = 1;
        var exp = Instant.now().plusSeconds(3600L);
        var statusListRef1 = new StatusListRef(uri, index, exp);
        var statusListRef2 = new StatusListRef(uri, index, exp);

        // When - save first reference
        var walletInstanceRefResult1 = walletInstanceStatusAdapter.saveStatusListRef(statusListRef1);

        // Then - verify first save
        assertThat(walletInstanceRefResult1).isEqualTo(walletInstanceReference);
        long firstSaveStatListCount = statusListRefRepository.count();
        long firstSaveWIStatCount = walletInstanceStatusRefRepository.count();
        assertThat(firstSaveStatListCount).isEqualTo(initStatListCount + 1);
        assertThat(firstSaveWIStatCount).isEqualTo(initWIStatCount + 1);

        var firstReference = walletInstanceStatusRefRepository.findByWalletInstanceReference(walletInstanceRefResult1).orElseThrow();
        assertThat(firstReference.getStatusListIndex()).isEqualTo(index);

        // When - save second reference with same URI and index
        var walletInstanceRefResult2 = walletInstanceStatusAdapter.saveStatusListRef(statusListRef2);

        // Then - verify no update occurred
        assertThat(walletInstanceRefResult2).isEqualTo(walletInstanceReference);
        assertThat(statusListRefRepository.count()).isEqualTo(firstSaveStatListCount);
        assertThat(walletInstanceStatusRefRepository.count()).isEqualTo(firstSaveWIStatCount);

        var existingReference = walletInstanceStatusRefRepository.findByWalletInstanceReference(walletInstanceRefResult2).orElseThrow();
        assertThat(existingReference.getWalletInstanceReference()).isEqualTo(walletInstanceReference);
        assertThat(existingReference.getStatusListIndex()).isEqualTo(index);
    }

    @Test
    void shouldUpdateExistingReferenceExpiryWhenDifferent() {
        // Given
        var walletInstanceReference = "81a01e456639120f1b0ea75fa2ee3989bb7400e5f171195ced3537f2485c15bb";
        URI uri = URI.create("https://bdr.de/test/WalletInstanceStatusAdapter");
        int index = 1;
        var initialExpiry = Instant.now().plusSeconds(3600L);
        var updatedExpiry = Instant.now().plusSeconds(7200L);
        var statusListRef1 = new StatusListRef(uri, index, initialExpiry);
        var statusListRef2 = new StatusListRef(uri, index, updatedExpiry);

        // When - save first reference with initial expiry
        var walletInstanceRefResult1 = walletInstanceStatusAdapter.saveStatusListRef(statusListRef1);

        // Then - verify initial state
        var afterFirstSave = walletInstanceStatusRefRepository.findByWalletInstanceReference(walletInstanceRefResult1).orElseThrow();
        assertThat(afterFirstSave.getExpiresAt()).isCloseTo(initialExpiry, byLessThan(1, ChronoUnit.SECONDS));

        // When - save second reference with a different expiry
        var walletInstanceRefResult2 = walletInstanceStatusAdapter.saveStatusListRef(statusListRef2);

        // Then - verify expiry was updated, no new entity was created
        assertThat(walletInstanceRefResult2).isEqualTo(walletInstanceReference);
        var updatedReference = walletInstanceStatusRefRepository.findByWalletInstanceReference(walletInstanceRefResult2).orElseThrow();
        assertThat(updatedReference.getExpiresAt()).isCloseTo(updatedExpiry, byLessThan(1, ChronoUnit.SECONDS));
    }

    @Test
    void shouldFindWalletInstanceReferences() {
        // Given
        var walletInstanceReference = "81a01e456639120f1b0ea75fa2ee3989bb7400e5f171195ced3537f2485c15bb";
        URI uri = URI.create("https://bdr.de/test/WalletInstanceStatusAdapter");
        int index = 1;
        var statusListRefEntity = statusListRefRepository.save(new StatusListRefEntity(uri));
        var exp = Instant.now().plusSeconds(3600L);
        walletInstanceStatusRefRepository.save(new WalletInstanceStatusRefEntity(walletInstanceReference, index, statusListRefEntity, exp));

        // When
        var found = walletInstanceStatusAdapter.findAllWalletInstanceRefs(uri, Set.of(index, 99));

        // Then
        assertThat(found)
            .hasSize(1)
            .first()
            .isEqualTo(walletInstanceReference);
    }

    @Test
    void shouldNotFindExpiredWalletIstanceReferences() {
        // Given
        var walletInstanceReference = "81a01e456639120f1b0ea75fa2ee3989bb7400e5f171195ced3537f2485c15bb";
        URI uri = URI.create("https://bdr.de/test/WalletInstanceStatusAdapter");
        int index = 1;
        var statusListRefEntity = statusListRefRepository.save(new StatusListRefEntity(uri));
        var expired = Instant.now().minusSeconds(3600L);
        walletInstanceStatusRefRepository.save(new WalletInstanceStatusRefEntity(walletInstanceReference, index, statusListRefEntity, expired));

        // When
        var found = walletInstanceStatusAdapter.findAllWalletInstanceRefs(uri, Set.of(index, 99));

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldHandleConcurrentSavesWithoutConflict() throws Exception {
        // Given
        var threadCount = 16;
        URI uri = URI.create("https://bdr.de/test/concurrency/" + UUID.randomUUID());
        int index = 1;
        var exp = Instant.now().plusSeconds(3600L);
        var statusListRef = new StatusListRef(uri, index, exp);
        var expectedWalletRef = statusListRef.generateIdentifier();

        long beforeSlCount = statusListRefRepository.count();
        long beforeWiCount = walletInstanceStatusRefRepository.count();

        var executor = Executors.newFixedThreadPool(threadCount);
        var startLatch = new CountDownLatch(1);
        var errors = new ConcurrentLinkedQueue<Throwable>();

        try {
            var futures = IntStream.range(0, threadCount)
                .mapToObj(_ -> executor.submit(() -> {
                    startLatch.await();
                    try {
                        var result = walletInstanceStatusAdapter.saveStatusListRef(statusListRef);
                        assertThat(result).isEqualTo(expectedWalletRef);
                    } catch (Throwable t) {
                        errors.add(t);
                    }
                    return null;
                }))
                .toList();

            startLatch.countDown();
            for (var f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }

            // Then - no exceptions from concurrent threads
            assertThat(errors)
                .as("Exceptions from concurrent threads: %s", errors)
                .isEmpty();

            // Exactly 1 row created in each table despite N concurrent attempts
            assertThat(statusListRefRepository.count()).isEqualTo(beforeSlCount + 1);
            assertThat(walletInstanceStatusRefRepository.count()).isEqualTo(beforeWiCount + 1);
        } finally {
            executor.shutdownNow();
            // Cleanup: no auto-rollback since NOT_SUPPORTED
            try {
                walletInstanceStatusRefRepository.findByWalletInstanceReference(expectedWalletRef)
                    .ifPresent(walletInstanceStatusRefRepository::delete);
                statusListRefRepository.findByUri(uri)
                    .ifPresent(statusListRefRepository::delete);
            } catch (Exception _) {
                // best-effort cleanup
            }
        }
    }
}
