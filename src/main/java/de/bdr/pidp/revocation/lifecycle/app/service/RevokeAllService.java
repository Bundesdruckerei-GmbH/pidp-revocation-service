/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.app.service;

import de.bdr.pidp.revocation.lifecycle.app.domain.RevokeAllInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RevokeAllService {
    protected static final int PMT_PAGE_SIZE = 250;
    protected static final int PID_PAGE_SIZE = PMT_PAGE_SIZE * 10;

    private final PidMasterTokenService tokenService;
    private final PidCredentialService pidCredentialService;

    public RevokeAllInfo revokeAll(boolean revokePmts) {
        // revoke PIDs with PMTs
        Pageable pageable = PageRequest.of(0, PMT_PAGE_SIZE);
        long nrPIDs = 0L;
        Page<Long> chunkOfPMTs;
        log.info("Starting revocation of all PIDs");
        do {
            chunkOfPMTs = tokenService.getAllValidMasterTokenIDs(pageable);
            nrPIDs += tokenService.revokePidCredentials(chunkOfPMTs.getContent());
            pageable = pageable.next();
        } while (chunkOfPMTs.hasNext());
        log.info("Finished revocation of {} PIDs", nrPIDs);

        // revoke remaining PIDs
        log.info("Starting Revocation of remaining PIDs");
        long nrRemainingPIDs = 0L;
        List<Long> chunkOfPIDs;
        do {
            chunkOfPIDs = pidCredentialService.getAllValid(PID_PAGE_SIZE);
            nrRemainingPIDs += pidCredentialService.revokePidCredentials(chunkOfPIDs);
        } while (chunkOfPIDs.size() == PID_PAGE_SIZE);
        log.info("Finished revocation of {} remaining PIDs", nrRemainingPIDs);

        // revoke PMTs
        long nrPMTs = 0L;
        if (revokePmts) {
            log.info("Starting revocation of all PMTs");
            nrPMTs = tokenService.revokeAllPidMasterTokens();
            log.info("Finished revocation of {} PMTs", nrPMTs);
        } else {
            log.info("PMTs will not be revoked");
        }

        return new RevokeAllInfo(nrPIDs + nrRemainingPIDs, nrPMTs);
    }
}
