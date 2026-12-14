/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.in.amqp;

import com.rabbitmq.client.Channel;
import de.bdr.pidp.revocation.lifecycle.app.service.PidMasterTokenService;
import de.bdr.pidp.revocation.shared.model.WalletInstancesRevocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletInstanceRevocationListenerTest {

    @Mock
    private PidMasterTokenService tokenService;

    @Mock
    private Channel channel;

    @Mock
    private Message message;

    @InjectMocks
    private WalletInstanceRevocationListener listener;

    private WalletInstancesRevocation revocationRequest;
    private MessageProperties messageProperties;
    private final long deliveryTag = 123L;

    @BeforeEach
    void setUp() {
        messageProperties = new MessageProperties();
        messageProperties.setMessageId(UUID.randomUUID().toString());
        when(message.getMessageProperties()).thenReturn(messageProperties);

        revocationRequest = new WalletInstancesRevocation();
        revocationRequest.setWalletInstanceReferences(List.of("ref"));
    }

    @Test
    void receiveMessageSuccessAck() throws IOException {
        // Act
        listener.receiveMessage(message, revocationRequest, channel, deliveryTag);

        // Assert
        verify(tokenService).revokePidMasterTokens(revocationRequest.getWalletInstanceReferences());
        verify(channel).basicAck(deliveryTag, false);
        verify(channel, never()).basicReject(anyLong(), anyBoolean());
    }

    @Test
    void receiveMessageServiceErrorRejectAndRequeue() throws IOException {
        // Arrange
        doThrow(new RuntimeException("Service error"))
                .when(tokenService).revokePidMasterTokens(any());

        // Act
        listener.receiveMessage(message, revocationRequest, channel, deliveryTag);

        // Assert
        verify(tokenService).revokePidMasterTokens(revocationRequest.getWalletInstanceReferences());
        verify(channel).basicReject(deliveryTag, true);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }
}
