/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AmqpConfig {
    // docs/async/wallet-instances-revocation-asyncapi.yml$channels.walletInstanceRevocationPublish.bindings.amqp.exchange.name
    public static final String DIRECT_EXCHANGE = "pid.direct";

    public static final String WALLET_INSTANCE_REVOCATION_ROUTING_KEY = "wallet.instance.revoked";
    public static final String WALLET_INSTANCE_REVOCATION_QUEUE = "revocation-service.wallet-instance-revocations";
    public static final String DL_QUEUE = "revocation-service.wallet-instance-revocations-dlq";

    private static final int DELIVERY_LIMIT = 5;
    private static final int DELAYED_RETRY_MIN = 10_000;
    private static final int DELAYED_RETRY_MAX = 30_000;

    @Bean
    public DirectExchange directExchange() {
        return new DirectExchange(DIRECT_EXCHANGE);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        var converter = new JacksonJsonMessageConverter();
        converter.setCreateMessageIds(true);
        return converter;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        var rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(jsonMessageConverter);
        rabbitTemplate.setExchange(DIRECT_EXCHANGE);
        return rabbitTemplate;
    }

    @Bean
    public Queue walletInstanceRevocationQueue() {
        return QueueBuilder.durable(WALLET_INSTANCE_REVOCATION_QUEUE)
            .quorum()
            .withArgument("x-dead-letter-exchange", "")
            .deadLetterRoutingKey(DL_QUEUE)
            // RabbitMQ 4.3 native delayed retry
            .withArgument("x-delivery-limit", DELIVERY_LIMIT)
            .withArgument("x-delayed-retry-type", "all")
            .withArgument("x-delayed-retry-min", DELAYED_RETRY_MIN)
            .withArgument("x-delayed-retry-max", DELAYED_RETRY_MAX)
            .build();
    }

    @Bean
    public Queue walletInstanceRevocationParkingLotQueue() {
        return QueueBuilder.durable(DL_QUEUE)
            .quorum()
            .build();
    }

    @Bean
    public Binding walletInstanceRevocationBinding(Queue walletInstanceRevocationQueue, DirectExchange directExchange) {
        return BindingBuilder.bind(walletInstanceRevocationQueue).to(directExchange).with(WALLET_INSTANCE_REVOCATION_ROUTING_KEY);
    }
}
