/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.lifecycle.adapter.in.amqp;

import com.rabbitmq.client.Channel;
import de.bdr.pidp.revocation.config.AmqpConfig;
import de.bdr.pidp.revocation.lifecycle.app.service.PidMasterTokenService;
import de.bdr.pidp.revocation.shared.model.WalletInstancesRevocation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@RequiredArgsConstructor
@Component
public class WalletInstanceRevocationListener {
    private final PidMasterTokenService tokenService;

    @RabbitListener(queues = AmqpConfig.WALLET_INSTANCE_REVOCATION_QUEUE, messageConverter = "jsonMessageConverter")
    public void receiveMessage(Message message,
                               @Payload @Valid WalletInstancesRevocation walletInstancesRevocation,
                               Channel channel,
                               @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            log.info("Received wallet instances revocation: {} with messageId {}", walletInstancesRevocation.toString(), message.getMessageProperties().getMessageId());
            tokenService.revokePidMasterTokens(walletInstancesRevocation.getWalletInstanceReferences());
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.warn("Error at wallet instances revocation", e);
            channel.basicReject(deliveryTag, true);
        }
    }
}
