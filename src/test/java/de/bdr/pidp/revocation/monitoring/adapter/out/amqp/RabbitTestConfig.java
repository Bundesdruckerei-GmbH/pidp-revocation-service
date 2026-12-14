/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.amqp;

import de.bdr.pidp.revocation.config.AmqpConfig;
import de.bdr.pidp.revocation.monitoring.app.domain.WalletInstancesRevocationEvent;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.support.converter.SimpleMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class RabbitTestConfig {

    protected static final String LISTENER_ID = "test";
    protected static final WalletInstancesRevocationEvent VALID_REVOCATION
        = new WalletInstancesRevocationEvent(List.of("ref1"), 4711L);

    @Bean(name = "simpleConverter")
    public MessageConverter simpleMessageConverter() {
        return new SimpleMessageConverter();
    }

    @Bean
    public Listener listener() {
        return new Listener();
    }

    public static class Listener {
        @RabbitListener(id = LISTENER_ID,
                bindings = @QueueBinding(
                        value = @Queue(autoDelete = "true"),
                        exchange = @Exchange(AmqpConfig.DIRECT_EXCHANGE),
                        key = AmqpConfig.WALLET_INSTANCE_REVOCATION_ROUTING_KEY),
                messageConverter = "simpleConverter")
        void testQueue(String in) {
            // invocation tested by RabbitListenerTestHarness
        }
    }
}
