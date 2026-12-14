/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.amqp;

import de.bdr.pidp.revocation.config.AmqpConfig;
import de.bdr.pidp.revocation.monitoring.app.domain.WalletInstancesRevocationEvent;
import de.bdr.pidp.revocation.shared.model.WalletInstancesRevocation;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WalletInstanceRevocationAdapter {
    private final RabbitTemplate rabbitTemplate;

    @Retryable(maxAttempts = 5, backoff = @Backoff(delay = 500))
    protected void notifyWalletInstanceRevocation(WalletInstancesRevocationEvent walletInstancesRevocation) {
        rabbitTemplate.convertAndSend(AmqpConfig.WALLET_INSTANCE_REVOCATION_ROUTING_KEY, map(walletInstancesRevocation));
    }

    private WalletInstancesRevocation map(WalletInstancesRevocationEvent walletInstancesRevocation) {
        return new WalletInstancesRevocation(walletInstancesRevocation.refs(), walletInstancesRevocation.verificationRunID());
    }
}
