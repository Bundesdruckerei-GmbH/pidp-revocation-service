/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.amqp;

import de.bdr.pidp.revocation.monitoring.app.domain.WalletInstancesRevocationEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WalletInstanceRevocationEventListener {
    private final WalletInstanceRevocationAdapter walletInstanceRevocationAdapter;

    @Async
    @EventListener
    public void onApplicationEvent(WalletInstancesRevocationEvent walletInstancesRevocation) {
        walletInstanceRevocationAdapter.notifyWalletInstanceRevocation(walletInstancesRevocation);
    }
}
