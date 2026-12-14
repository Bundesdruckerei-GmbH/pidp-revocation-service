/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.trust;

import de.bdr.pidp.revocation.TestCerts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
    "revocation.monitoring.trust.trust-anchors[0]=classpath:certificates/chain/test_ca.cer",
    "revocation.monitoring.trust.trust-anchors[1]=classpath:certificates/selfsigned/test_self_signed.cer"
})
class TrustAnchorProviderIT {

    @Autowired
    private TrustAnchorProvider subject;

    @Test
    void shouldProvideTrustAnchors() {
        var trustAnchors = subject.getTrustAnchors();

        assertThat(trustAnchors).contains(TestCerts.CHAIN_TRUST_ANCHOR, TestCerts.SELF_SIGNED);
    }
}
