package com.jaliem.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class TransferListener {

    private static final Logger log = LoggerFactory.getLogger(TransferListener.class);

    // Delivery is at-least-once, so handle() must be safe to run twice for the same transferId.
    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void on(TransferCompletedMessage m) {
        log.info("Notify wallet {}: received {} from wallet {} (transfer {})",
                m.toWalletId(), m.amount(), m.fromWalletId(), m.transferId());
    }
}
