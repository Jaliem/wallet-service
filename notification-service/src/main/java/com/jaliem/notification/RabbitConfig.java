package com.jaliem.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class RabbitConfig {

    static final String QUEUE = "notification.transfer-completed";

    @Bean
    TopicExchange walletEvents() {
        return new TopicExchange("wallet.events");
    }

    @Bean
    Queue transferQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    Binding transferBinding(Queue transferQueue, TopicExchange walletEvents) {
        return BindingBuilder.bind(transferQueue).to(walletEvents).with("transfer.completed");
    }

    @Bean
    MessageConverter jsonMessageConverter(ObjectMapper mapper) {
        return converter(mapper);
    }

    /** Ignore the sender's class name header and use our own listener parameter type instead. */
    static Jackson2JsonMessageConverter converter(ObjectMapper mapper) {
        Jackson2JsonMessageConverter c = new Jackson2JsonMessageConverter(mapper);
        DefaultJackson2JavaTypeMapper types = new DefaultJackson2JavaTypeMapper();
        types.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        c.setJavaTypeMapper(types);
        return c;
    }
}
