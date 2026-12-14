/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.app.service;

import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.LifecycleStatus;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidCredentialLifecycleAdapter;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidMasterTokenStatusAdapter;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.StatusListServiceAdapter;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenIDAlreadyExistsException;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenInfo;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenNotFoundException;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenStatus;
import de.bdr.pidp.revocation.lifecycle.port.out.StatusListRegistrationPort;
import de.bdr.pidp.revocation.shared.LogType;
import de.bdr.pidp.revocation.shared.domain.StatusListRef;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
public class PidMasterTokenService {
    private static final int MAX_VALID_PMT = 2;

    private final PidMasterTokenStatusAdapter adapter;
    private final PidCredentialLifecycleAdapter lifecycleAdapter;
    private final StatusListRegistrationPort statusListRegistrar;
    private final StatusListServiceAdapter statusListServiceAdapter;

    @Transactional
    public void initLifecycle(TokenInfo tokenInfo, @Nullable StatusListRef walletInstStatListRef) {
        var registration = walletInstStatListRef != null ? statusListRegistrar.register(walletInstStatListRef) : null;

        try {
            adapter.initLifecycle(tokenInfo, registration != null ? registration.walletInstanceRef() : null);
            log.info("New PID Master Token lifecycle initialized");
        } catch (TokenIDAlreadyExistsException e) {
            try (var _ = LogType.mdcContext(LogType.Value.SECURITY)) {
                log.error("Lifecycle initialization for existing token ID attempted");
            }
            throw e;
        }
        revokeOldPidMasterTokens(tokenInfo.pseudonym());
    }

    @Transactional
    public void updateLifecycleStatusListRef(String tokenID, StatusListRef walletInstStatListRef) {
        var registration = statusListRegistrar.register(walletInstStatListRef);

        var updated = adapter.updateStatusListRef(tokenID, registration.walletInstanceRef());
        if (!updated) {
            throw new TokenNotFoundException("PID Master Token lifecycle not found for the provided tokenID");
        }
        log.info("PID Master Token lifecycle Status List ref updated");
    }

    @Transactional
    public long revokeAllPidMasterTokens() {
        return adapter.revokeAll();
    }

    public Page<Long> getAllValidMasterTokenIDs(Pageable pageable) {
        return adapter.findAllValid(pageable);
    }

    @Transactional
    public long revokePidCredentials(List<Long> masterTokenIDList) {
        return revokePidCredentialsByPidMasterTokenIDs(masterTokenIDList);
    }

    public TokenStatus getLifecycleStatus(String tokenID) {
        var status = adapter.findLifecycleStatus(tokenID)
            .orElseThrow(() -> new TokenNotFoundException("PID Master Token lifecycle not found for the provided tokenID"));
        log.info("PID Master Token lifecycle status found: {}", status);
        return status;
    }

    private void revokeOldPidMasterTokens(String pseudonym) {
        List<Long> validMasterTokenIDList = adapter.findAllValidByPseudonym(pseudonym);
        if (validMasterTokenIDList.size() > MAX_VALID_PMT) {
            log.info("Revoking old PID Master Tokens for pseudonym");

            List<Long> masterTokenIDList =
                adapter.invalidateStatus(validMasterTokenIDList.subList(MAX_VALID_PMT, validMasterTokenIDList.size()));

            revokePidCredentialsByPidMasterTokenIDs(masterTokenIDList);
        }
    }

    @Transactional
    public void revokePidMasterTokens(List<String> walletInstanceReferences) {
        log.info("Revoking PID Master Tokens with wallet instance references: {}", walletInstanceReferences);

        List<Long> masterTokenIDList = adapter.updateStatus(walletInstanceReferences, LifecycleStatus.INVALID);

        revokePidCredentialsByPidMasterTokenIDs(masterTokenIDList);
    }

    private long revokePidCredentialsByPidMasterTokenIDs(List<Long> masterTokenIDList) {
        var affectedPidCredentials = lifecycleAdapter.bulkUpdateStatusByPidMasterTokenIDs(masterTokenIDList, LifecycleStatus.INVALID);

        statusListServiceAdapter.updateStatus(affectedPidCredentials);

        return affectedPidCredentials.size();
    }
}
