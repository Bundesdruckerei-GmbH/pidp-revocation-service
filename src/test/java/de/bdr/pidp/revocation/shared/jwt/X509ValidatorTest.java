/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.shared.jwt;

import ch.qos.logback.classic.Level;
import de.bdr.pidp.revocation.TestCerts;
import de.bdr.pidp.revocation.util.log.LogEvents;
import de.bdr.pidp.revocation.util.log.TestLogEvents;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.cert.CertPathValidatorException;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Isolated
@LogEvents(X509Validator.class)
class X509ValidatorTest {

    private final X509Validator validator = new X509Validator(true);
    private final X509Validator validatorNoSelfSigned = new X509Validator(false);

    @BeforeAll
    void setNoCrlCheckAndSelfSignedAllowed() {
        ReflectionTestUtils.setField(validator, "doCrlCheck", false);
    }

    @Test
    void validateSelfSignedCertificate() {
        var anchorCert = TestCerts.SELF_SIGNED_SINGLETON_SET;

        assertThatNoException()
            .isThrownBy(() -> validator.validate(anchorCert, List.of(TestCerts.SELF_SIGNED)));
    }

    @Test
    void validateSelfSignedCertificateWhenSelfSignedNotAllowed(TestLogEvents.Capturer capturer) {
        var anchorCert = TestCerts.SELF_SIGNED_SINGLETON_SET;

        assertThatThrownBy(() -> validatorNoSelfSigned.validate(anchorCert, List.of(TestCerts.SELF_SIGNED)))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(X509Validator.ValidationExceptionReason.SELF_SIGNED);
        assertSecurityWarnLog(capturer, "untrusted certificate, reason: SELF_SIGNED");
    }

    @Test
    void validateSelfSignedCertificateWithListOfAnchorCerts() {
        var anchorCerts = Set.of(TestCerts.SELF_SIGNED, TestCerts.CHAIN_TRUST_ANCHOR);

        assertThatNoException()
            .isThrownBy(() -> validator.validate(anchorCerts, List.of(TestCerts.SELF_SIGNED)));
    }

    @Test
    void validateSelfSignedCertificateWithListOfAnchorCertsWhenSelfSignedNotAllowed(TestLogEvents.Capturer capturer) {
        var anchorCerts = Set.of(TestCerts.SELF_SIGNED, TestCerts.CHAIN_TRUST_ANCHOR);

        assertThatThrownBy(() -> validatorNoSelfSigned.validate(anchorCerts, List.of(TestCerts.SELF_SIGNED)))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(X509Validator.ValidationExceptionReason.SELF_SIGNED);
        assertSecurityWarnLog(capturer, "untrusted certificate, reason: SELF_SIGNED");
    }

    @Test
    void validateCertificateChainContainsTrustAnchor(TestLogEvents.Capturer capturer) {
        var anchorCert = TestCerts.CHAIN_TRUST_ANCHOR_SINGLETON_SET;
        var fullChain = List.of(TestCerts.CHAIN_EXCLUDING_TRUST_ANCHOR.getFirst(), TestCerts.CHAIN_EXCLUDING_TRUST_ANCHOR.getLast(), TestCerts.CHAIN_TRUST_ANCHOR);

        assertThatThrownBy(() -> validator.validate(anchorCert, fullChain))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(X509Validator.ValidationExceptionReason.CHAIN_CONTAINS_TRUST_ANCHOR);
        assertSecurityWarnLog(capturer, "invalid certificate, reason: CHAIN_CONTAINS_TRUST_ANCHOR");
    }

    @Test
    void validateChain() {
        var anchorCert = TestCerts.CHAIN_TRUST_ANCHOR_SINGLETON_SET;

        assertThatNoException()
            .isThrownBy(() -> validator.validate(anchorCert, TestCerts.CHAIN_EXCLUDING_TRUST_ANCHOR));
    }

    @Test
    void validateChainWithListOfAnchorCerts() {
        var anchorCerts = Set.of(TestCerts.SELF_SIGNED, TestCerts.CHAIN_TRUST_ANCHOR);

        assertThatNoException()
            .isThrownBy(() -> validator.validate(anchorCerts, TestCerts.CHAIN_EXCLUDING_TRUST_ANCHOR));
    }

    @Test
    void validateSubCa() {
        var anchorCert = TestCerts.CHAIN_TRUST_ANCHOR_SINGLETON_SET;
        var subCa = List.of(TestCerts.CHAIN_EXCLUDING_TRUST_ANCHOR.getLast());

        assertThatNoException()
            .isThrownBy(() -> validator.validate(anchorCert, subCa));
    }

    @Test
    void validateNoAnchor(TestLogEvents.Capturer capturer) {
        var anchorCert = TestCerts.CHAIN_TRUST_ANCHOR_SINGLETON_SET;

        assertThatThrownBy(() -> validator.validate(anchorCert, List.of(TestCerts.UNKNOWN_LEAF)))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(CertPathValidatorException.BasicReason.UNSPECIFIED);
        assertSecurityWarnLog(capturer, "untrusted certificate, reason: UNSPECIFIED");
    }

    @Test
    void validateFalseAnchor() {
        var anchorCert = TestCerts.CHAIN_PIDP_TRUST_ANCHOR_SINGLETON_SET;

        assertThatThrownBy(() -> validator.validate(anchorCert, TestCerts.CHAIN_EXCLUDING_TRUST_ANCHOR))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(CertPathValidatorException.BasicReason.UNSPECIFIED);
    }

    @Test
    void validateCertificateExpired(TestLogEvents.Capturer capturer) {
        var anchorCert = Set.of(TestCerts.EXPIRED_TRUST_ANCHOR);

        assertThatThrownBy(() -> validator.validate(anchorCert, List.of(TestCerts.EXPIRED_LEAF)))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(CertPathValidatorException.BasicReason.EXPIRED);
        assertSecurityWarnLog(capturer, "expired certificate, reason: EXPIRED");
    }

    @Test
    void validateCertificateUnknown(TestLogEvents.Capturer capturer) {
        var anchorCert = Set.of(TestCerts.INVALID_SIGNATURE);

        assertThatThrownBy(() -> validator.validate(anchorCert, List.of(TestCerts.INVALID_SIGNATURE)))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(CertPathValidatorException.BasicReason.INVALID_SIGNATURE);
        assertSecurityWarnLog(capturer, "untrusted certificate, reason: INVALID_SIGNATURE");
    }

    @Test
    void validateCertificateVersion1(TestLogEvents.Capturer capturer) {
        assertThatThrownBy(() -> validator.validate(Set.of(TestCerts.INVALID_VERSION_1), List.of(TestCerts.INVALID_VERSION_1)))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(X509Validator.ValidationExceptionReason.INVALID_VERSION);
        assertSecurityWarnLog(capturer, "invalid certificate, reason: INVALID_VERSION");
    }

    @Test
    void validateAttestationCertificateInvalidCriticalExtension(TestLogEvents.Capturer capturer) {
        assertThatThrownBy(() -> validator.validate(Set.of(TestCerts.INVALID_CRITICAL_EXT), List.of(TestCerts.INVALID_CRITICAL_EXT)))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(X509Validator.ValidationExceptionReason.NOT_ALLOWED_CRITICAL_EXTENSION);
        assertSecurityWarnLog(capturer, "invalid certificate, reason: NOT_ALLOWED_CRITICAL_EXTENSION");
    }

    @Test
    void validateAttestationCertificatePathLen(TestLogEvents.Capturer capturer) {
        var anchorCerts = TestCerts.readClientCertificate("/certificates/invalid/test_invalid_pathlen_root.crt");
        var chain = TestCerts.readClientCertificate("/certificates/invalid/test_invalid_pathlen.crt");

        assertThatThrownBy(() -> validator.validate(Set.of(anchorCerts.getLast()), chain))
            .asInstanceOf(InstanceOfAssertFactories.type(CertPathValidatorException.class))
            .extracting(CertPathValidatorException::getReason).isEqualTo(CertPathValidatorException.BasicReason.UNSPECIFIED);
        assertSecurityWarnLog(capturer, "untrusted certificate, reason: UNSPECIFIED");
    }

    private static void assertSecurityWarnLog(TestLogEvents.Capturer capturer, String messagePart) {
        assertThat(capturer.events()).anySatisfy(e -> {
            assertThat(e.getFormattedMessage()).contains(messagePart);
            assertThat(e.getLevel()).isEqualTo(Level.WARN);
            assertThat(e).matches(TestLogEvents.hasMDCProperty("logType", "security"));
        });
    }
}
