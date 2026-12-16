package com.jaliem.wallet;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends the event only after the DB transaction commits, so a rolled-back transfer never notifies anyone. */
@Component
public class TransferEventPublisher {

    public static final String EXCHANGE = "wallet.events";
    public static final String ROUTING_KEY = "transfer.completed";

    private final RabbitTemplate rabbit;

    public TransferEventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    // ponytail: no outbox. If the broker is down right after commit the event is lost. Upgrade path: transactional outbox table.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(TransferCompleted event) {
        rabbit.convertAndSend(EXCHANGE, ROUTING_KEY, event);
    }
}
