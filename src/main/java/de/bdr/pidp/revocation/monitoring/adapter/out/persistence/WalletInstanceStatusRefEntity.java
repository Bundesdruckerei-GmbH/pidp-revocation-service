/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(name = "wallet_instance_status_reference")
public class WalletInstanceStatusRefEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "wallet_instance_reference", nullable = false)
    private String walletInstanceReference;

    @Column(name = "status_list_index", nullable = false)
    private int statusListIndex;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @ManyToOne
    @JoinColumn(name = "status_list_reference_id", nullable = false)
    private StatusListRefEntity statusListRefEntity;

    public WalletInstanceStatusRefEntity() {
    }

    public WalletInstanceStatusRefEntity(String walletInstanceReference, int statusListIndex, StatusListRefEntity statusListRefEntity, Instant expiresAt) {
        this.walletInstanceReference = walletInstanceReference;
        this.statusListIndex = statusListIndex;
        this.statusListRefEntity = statusListRefEntity;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
