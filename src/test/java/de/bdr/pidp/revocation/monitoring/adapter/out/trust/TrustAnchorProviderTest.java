/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.trust;

import de.bdr.pidp.revocation.monitoring.adapter.out.trust.config.TrustConfig;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrustAnchorProviderTest {

    @Test
    void shouldFailInitializationOnMisconfiguration() {
        var invalidConfig = new TrustConfig();
        invalidConfig.setTrustAnchors(List.of(
            new FileSystemResource("does/not/exist.pem")
        ));

        assertThatThrownBy(() -> new TrustAnchorProvider(invalidConfig))
            .isInstanceOf(TrustAnchorInitException.class);
    }
}
