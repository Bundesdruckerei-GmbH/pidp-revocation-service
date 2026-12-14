/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PidMasterTokenStatusRepository extends JpaRepository<PidMasterTokenStatusEntity, Long> {

    boolean existsByTokenIDEquals(String tokenID);

    Optional<PidMasterTokenStatusEntity> findByTokenIDEquals(String tokenID);

    List<PidMasterTokenStatusEntity> findAllByWalletInstanceRefIn(List<String> walletInstanceRef);

    @Query(value = "select pmt from PidMasterTokenStatusEntity pmt where pmt.pseudonym = ?1 and pmt.lifecycleStatus = LifecycleStatus.VALID ORDER BY pmt.createdAt desc")
    List<PidMasterTokenStatusEntity> findAllValidByPseudonymOrderByCreatedAtDesc(String pseudonym);

    List<PidMasterTokenStatusEntity> findAllByIdIn(List<Long> ids);

    void deleteAllByTokenIDIn(List<String> tokenIDs);

    @Modifying(clearAutomatically = true)
    @Query(value = "update pid_master_token_status set status = 'INVALID' where status = 'VALID' and expiration > CURRENT_TIMESTAMP", nativeQuery = true)
    long revokeAllValidAndNotExpired();

    @Query(value = "select pmt.id from PidMasterTokenStatusEntity pmt where pmt.lifecycleStatus = LifecycleStatus.VALID and pmt.expirationTime > CURRENT_TIMESTAMP")
    Page<Long> findAllValidAndNotExpired(Pageable pageable);
}
