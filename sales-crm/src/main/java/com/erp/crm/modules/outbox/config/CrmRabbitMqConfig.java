package com.erp.crm.modules.outbox.config;

import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnClass(RabbitTemplate.class)
public class CrmRabbitMqConfig {

    @Value("${crm.outbox.rabbitmq.exchange:erp.crm.exchange}")
    private String crmExchangeName;

    @Bean
    public DirectExchange crmDomainEventsExchange() {
        return ExchangeBuilder.directExchange(crmExchangeName)
                .durable(true)
                .build();
    }
}
