/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.out.persistence;

import de.bdr.pidp.revocation.lifecycle.app.domain.TokenIDAlreadyExistsException;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenInfo;
import de.bdr.pidp.revocation.lifecycle.app.domain.TokenStatus;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@NullMarked
@Service
public class PidMasterTokenStatusAdapter {

    private final PidMasterTokenStatusRepository repository;

    public PidMasterTokenStatusAdapter(PidMasterTokenStatusRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void initLifecycle(TokenInfo tokenInfo, @Nullable String walletInstanceStatusRef) {
        if (repository.existsByTokenIDEquals(tokenInfo.tokenID())) {
            throw new TokenIDAlreadyExistsException("Lifecycle for PID Master Token with TokenID already exists");
        }
        var token = new PidMasterTokenStatusEntity(tokenInfo.tokenID(), tokenInfo.pseudonym(), tokenInfo.clientID(), tokenInfo.expiration());
        if (walletInstanceStatusRef != null) {
            token.setWalletInstanceRef(walletInstanceStatusRef);
        }

        repository.save(token);
    }

    @Transactional
    public List<Long> updateStatus(List<String> walletInstanceRefs, LifecycleStatus newStatus) {
        var pidMasterTokenStatusEntities = repository.findAllByWalletInstanceRefIn(walletInstanceRefs);
        pidMasterTokenStatusEntities.forEach(pmt -> pmt.setLifecycleStatus(newStatus));
        repository.saveAll(pidMasterTokenStatusEntities);
        return pidMasterTokenStatusEntities.stream().map(PidMasterTokenStatusEntity::getId).toList();
    }

    /**
     * @return true when the entity was found and updated, false when the entity was not found
     */
    @Transactional
    public boolean updateStatusListRef(String tokenID, String walletInstanceStatusRef) {
        var pmt = repository.findByTokenIDEquals(tokenID);
        if (pmt.isEmpty()) {
            return false;
        }
        pmt.get().setWalletInstanceRef(walletInstanceStatusRef);
        return true;
    }

    @Transactional
    public long revokeAll() {
        return repository.revokeAllValidAndNotExpired();
    }

    public List<Long> findAllValidByPseudonym(String pseudonym) {
        return repository.findAllValidByPseudonymOrderByCreatedAtDesc(pseudonym).stream().map(PidMasterTokenStatusEntity::getId).toList();
    }

    public Page<Long> findAllValid(Pageable pageable) {
        return repository.findAllValidAndNotExpired(pageable);
    }

    public List<Long> invalidateStatus(List<Long> ids) {
        var pidMasterTokenStatusEntities = repository.findAllByIdIn(ids);
        pidMasterTokenStatusEntities.forEach(pmt -> pmt.setLifecycleStatus(LifecycleStatus.INVALID));
        repository.saveAll(pidMasterTokenStatusEntities);
        return pidMasterTokenStatusEntities.stream().map(PidMasterTokenStatusEntity::getId).toList();
    }

    public Optional<TokenStatus> findLifecycleStatus(String tokenID) {
        return repository.findByTokenIDEquals(tokenID)
            .map(PidMasterTokenStatusEntity::getLifecycleStatus)
            .map(this::map);
    }

    private TokenStatus map(LifecycleStatus lifecycleStatus) {
        return switch (lifecycleStatus) {
            case VALID -> TokenStatus.VALID;
            case INVALID -> TokenStatus.INVALID;
        };
    }
}
