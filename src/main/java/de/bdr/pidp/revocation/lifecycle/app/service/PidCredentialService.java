/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.app.service;

import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.LifecycleStatus;
import de.bdr.pidp.revocation.lifecycle.adapter.out.persistence.PidCredentialLifecycleAdapter;
import de.bdr.pidp.revocation.lifecycle.adapter.out.rest.StatusListServiceAdapter;
import de.bdr.pidp.revocation.lifecycle.app.domain.CredentialInfo;
import de.bdr.pidp.revocation.lifecycle.app.domain.PidCredentialLifecycleAlreadyExistsException;
import de.bdr.pidp.revocation.lifecycle.app.domain.PidMasterTokenNotExistException;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenNotFoundException;
import de.bdr.pidp.revocation.shared.LogType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PidCredentialService {
    private final PidCredentialLifecycleAdapter pidCredentialLifecycleAdapter;
    private final StatusListServiceAdapter statusListServiceAdapter;

    public void initPidCredentialLifecycle(String pidMasterTokenID, List<CredentialInfo> credentialInfoList) {
        try {
            pidCredentialLifecycleAdapter.initPidCredentialLifeCycle(pidMasterTokenID, credentialInfoList);
            log.info("New list of PID Credential lifecycle initialized");
        } catch (TokenNotFoundException te) {
            throw new PidMasterTokenNotExistException(te.getMessage());
        } catch (PidCredentialLifecycleAlreadyExistsException e) {
            try (var _ = LogType.mdcContext(LogType.Value.SECURITY)) {
                log.error("Lifecycle initialization for existing PID credential attempted", e.getCause());
            }
            throw e;
        }
    }

    public List<Long> getAllValid(long limit) {
        return pidCredentialLifecycleAdapter.findAllValid(limit);
    }

    @Transactional
    public long revokePidCredentials(List<Long> ids) {
        var affectedPidCredentials = pidCredentialLifecycleAdapter.bulkUpdateStatus(ids, LifecycleStatus.INVALID);

        statusListServiceAdapter.updateStatus(affectedPidCredentials);

        return affectedPidCredentials.size();
    }
}
