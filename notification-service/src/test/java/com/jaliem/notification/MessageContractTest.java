package com.jaliem.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

/** The JSON that wallet-service sends must deserialize into our message class. */
class MessageContractTest {

    @Test
    void readsWalletServiceJson() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        String json = """
                {"transferId":7,"fromWalletId":1,"toWalletId":2,"amount":40.00,"occurredAt":"2026-12-16T10:00:00Z"}
                """;
        MessageProperties props = new MessageProperties();
        props.setContentType("application/json");
        props.setHeader("__TypeId__", "com.jaliem.wallet.TransferCompleted"); // class that does not exist here
        props.setInferredArgumentType(TransferCompletedMessage.class);

        Object result = RabbitConfig.converter(mapper).fromMessage(new Message(json.getBytes(), props));

        assertThat(result).isInstanceOf(TransferCompletedMessage.class);
        TransferCompletedMessage m = (TransferCompletedMessage) result;
        assertThat(m.transferId()).isEqualTo(7L);
        assertThat(m.amount()).isEqualByComparingTo(new BigDecimal("40.00"));
    }
}
