/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.out.persistence;

import de.bdr.pidp.revocation.lifecycle.app.domain.ListInfo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PidCredentialLifecycleRepository extends JpaRepository<PidCredentialLifecycleEntity, Long> {

    @Modifying(clearAutomatically = true)
    @Query(value = "UPDATE pid_credential_lifecycle SET status = CAST(:status AS lifecycle_status) WHERE status='VALID' AND pid_master_token_status_id IN :pidMasterTokenIDs RETURNING list_id, list_index", nativeQuery = true)
    List<ListInfo> updateStatusByPidMasterTokens(@Param("pidMasterTokenIDs") List<Long> pidMasterTokenIDs, @Param("status") String status);

    @Query(value = "select pid.id from PidCredentialLifecycleEntity pid where pid.status = LifecycleStatus.VALID and pid.expirationTime > CURRENT_TIMESTAMP limit :limit")
    List<Long> findAllValidAndNotExpired(long limit);

    @Modifying(clearAutomatically = true)
    @Query(value = "UPDATE pid_credential_lifecycle SET status = CAST(:status AS lifecycle_status) WHERE status='VALID' AND id IN :ids RETURNING list_id, list_index", nativeQuery = true)
    List<ListInfo> updateStatusById(@Param("ids") List<Long> ids, @Param("status") String status);
}
