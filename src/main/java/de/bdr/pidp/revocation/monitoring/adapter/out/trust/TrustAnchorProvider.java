/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.trust;

import de.bdr.pidp.revocation.monitoring.adapter.out.trust.config.TrustConfig;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
@Component
public class TrustAnchorProvider {

    private final Set<X509Certificate> trustAnchors;

    TrustAnchorProvider(TrustConfig trustConfig) throws CertificateException {
        CertificateFactory cf = CertificateFactory.getInstance("X509");
        trustAnchors = trustConfig.getTrustAnchors().stream()
            .map(path -> {
                try (var is = path.getInputStream()) {
                    return (X509Certificate) cf.generateCertificate(is);
                } catch (IOException | CertificateException e) {
                    throw new TrustAnchorInitException("Initializing trust anchors failed", e);
                }
            })
            .collect(Collectors.toUnmodifiableSet());
    }
}
