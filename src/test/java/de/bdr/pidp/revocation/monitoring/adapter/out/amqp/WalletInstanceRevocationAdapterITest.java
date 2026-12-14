/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.monitoring.adapter.out.amqp;

import de.bdr.pidp.revocation.config.AmqpConfig;
import de.bdr.pidp.revocation.shared.model.WalletInstancesRevocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.test.RabbitListenerTest;
import org.springframework.amqp.rabbit.test.RabbitListenerTestHarness;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static de.bdr.pidp.revocation.monitoring.adapter.out.amqp.RabbitTestConfig.VALID_REVOCATION;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest
@RabbitListenerTest
@Import({RabbitTestConfig.class})
class WalletInstanceRevocationAdapterITest {

    @MockitoSpyBean(name = "rabbitTemplate")
    private RabbitTemplate rabbitTemplate;

    @MockitoSpyBean
    private WalletInstanceRevocationAdapter walletInstanceRevocationAdapter;

    @Autowired
    private WalletInstanceRevocationEventListener walletInstanceRevocationEventListener;

    @Autowired
    private RabbitListenerTestHarness harness;

    @AfterEach
    void tearDown() {
        reset(rabbitTemplate);
        reset(harness.<RabbitTestConfig.Listener>getSpy(RabbitTestConfig.LISTENER_ID));
    }

    @DisplayName("should send revocation message")
    @Test
    void test001() throws Exception {
        // given
        RabbitTestConfig.Listener listener = harness.getSpy(RabbitTestConfig.LISTENER_ID);
        var answer = harness.getLatchAnswerFor(RabbitTestConfig.LISTENER_ID, 1);
        doAnswer(answer).when(listener).testQueue(anyString());

        // when
        walletInstanceRevocationEventListener.onApplicationEvent(VALID_REVOCATION);

        // then
        answer.await(2);
        verify(walletInstanceRevocationAdapter).notifyWalletInstanceRevocation(VALID_REVOCATION);
        verify(listener).testQueue("""
                {"walletInstanceReferences":["%s"],\
                "verificationRunID":%d}""".formatted(VALID_REVOCATION.refs().getFirst(), VALID_REVOCATION.verificationRunID()));
    }

    @DisplayName("should retry on exception")
    @Test
    void test002() throws InterruptedException {
        // given
        doThrow(AmqpException.class).doCallRealMethod()
            .when(rabbitTemplate).convertAndSend(eq(AmqpConfig.WALLET_INSTANCE_REVOCATION_ROUTING_KEY), any(WalletInstancesRevocation.class));
        RabbitTestConfig.Listener listener = harness.getSpy(RabbitTestConfig.LISTENER_ID);
        var answer = harness.getLatchAnswerFor(RabbitTestConfig.LISTENER_ID, 1);
        doAnswer(answer).when(listener).testQueue(anyString());

        // when
        walletInstanceRevocationEventListener.onApplicationEvent(VALID_REVOCATION);

        // then
        answer.await(2);
        verify(walletInstanceRevocationAdapter, times(2)).notifyWalletInstanceRevocation(VALID_REVOCATION);
        verify(listener).testQueue(anyString());
        verify(rabbitTemplate, times(2)).convertAndSend(anyString(), any(WalletInstancesRevocation.class));
    }
}
