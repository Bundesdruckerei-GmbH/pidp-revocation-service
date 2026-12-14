/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.amqp;

import de.bdr.pidp.revocation.config.AmqpConfig;
import de.bdr.pidp.revocation.shared.model.WalletInstancesRevocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static de.bdr.pidp.revocation.monitoring.adapter.out.amqp.RabbitTestConfig.VALID_REVOCATION;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class WalletInstanceRevocationAdapterTest {
    @Captor
    private ArgumentCaptor<WalletInstancesRevocation> amqpMessage;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private WalletInstanceRevocationAdapter walletInstanceRevocationAdapter;

    @Test
    void shouldSendMessage() {
        walletInstanceRevocationAdapter.notifyWalletInstanceRevocation(VALID_REVOCATION);

        verify(rabbitTemplate).convertAndSend(eq(AmqpConfig.WALLET_INSTANCE_REVOCATION_ROUTING_KEY), amqpMessage.capture());
        var message = amqpMessage.getValue();
        assertThat(message.getVerificationRunID()).isEqualTo(VALID_REVOCATION.verificationRunID());
        assertThat(message.getWalletInstanceReferences()).isEqualTo(VALID_REVOCATION.refs());
    }
}
