package com.example.wallet.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE_NAME = "wallet.events.exchange";
    public static final String QUEUE_NAME = "wallet.events.queue";
    public static final String ROUTING_KEY = "wallet.updated";

    @Bean
    public DirectExchange walletExchange() {
        return new DirectExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue walletQueue() {
        return new Queue(QUEUE_NAME, true);
    }

    @Bean
    public Binding walletBinding(Queue walletQueue, DirectExchange walletExchange) {
        return BindingBuilder.bind(walletQueue)
                .to(walletExchange)
                .with(ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         MessageConverter jsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter);
        return template;
    }
}
