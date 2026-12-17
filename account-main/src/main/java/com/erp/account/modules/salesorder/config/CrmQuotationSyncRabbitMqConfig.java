package com.erp.account.modules.salesorder.config;

import lombok.extern.slf4j.Slf4j;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
@ConditionalOnClass(RabbitTemplate.class)
@Slf4j
public class CrmQuotationSyncRabbitMqConfig {

    @Value("${erp.crm.rabbitmq.exchange:erp.crm.exchange}")
    private String crmExchangeName;

    @Value("${erp.crm.rabbitmq.dlx-exchange:erp.account.crm.dlx}")
    private String crmDlxExchangeName;

    @Value("${erp.crm.rabbitmq.quotation-converted-queue:erp.account.crm.quotation.converted.queue}")
    private String quotationConvertedQueueName;

    @Value("${erp.crm.rabbitmq.quotation-converted-routing-key:crm.quotation.converted}")
    private String quotationConvertedRoutingKey;

    @Value("${erp.crm.rabbitmq.quotation-converted-dlq:erp.account.crm.quotation.converted.dlq}")
    private String quotationConvertedDlqName;

    @Value("${erp.crm.rabbitmq.quotation-converted-dlq-routing-key:crm.quotation.converted.dlq}")
    private String quotationConvertedDlqRoutingKey;

    @Bean
    public DirectExchange crmSyncExchange() {
        return ExchangeBuilder.directExchange(crmExchangeName)
                .durable(true)
                .build();
    }

    @Bean
    public DirectExchange crmSyncDlxExchange() {
        return ExchangeBuilder.directExchange(crmDlxExchangeName)
                .durable(true)
                .build();
    }

    @Bean
    public Queue crmQuotationConvertedQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", crmDlxExchangeName);
        args.put("x-dead-letter-routing-key", quotationConvertedDlqRoutingKey);
        return QueueBuilder.durable(quotationConvertedQueueName)
                .withArguments(args)
                .build();
    }

    @Bean
    public Queue crmQuotationConvertedDlq() {
        return QueueBuilder.durable(quotationConvertedDlqName)
                .build();
    }

    @Bean
    public Binding crmQuotationConvertedBinding(Queue crmQuotationConvertedQueue, DirectExchange crmSyncExchange) {
        return BindingBuilder.bind(crmQuotationConvertedQueue)
                .to(crmSyncExchange)
                .with(quotationConvertedRoutingKey);
    }

    @Bean
    public Binding crmQuotationConvertedDlqBinding(Queue crmQuotationConvertedDlq, DirectExchange crmSyncDlxExchange) {
        return BindingBuilder.bind(crmQuotationConvertedDlq)
                .to(crmSyncDlxExchange)
                .with(quotationConvertedDlqRoutingKey);
    }

    @Bean
    public MethodInterceptor crmSyncRetryInterceptor() {
        return RetryInterceptorBuilder.stateless()
                .maxRetries(3)
                .backOffOptions(1000L, 2.0, 10000L)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build();
    }

    @Bean(name = "crmSyncRabbitListenerContainerFactory")
    public SimpleRabbitListenerContainerFactory crmSyncRabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MethodInterceptor crmSyncRetryInterceptor) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setAdviceChain(crmSyncRetryInterceptor);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
