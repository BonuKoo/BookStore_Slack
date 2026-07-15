package com.bookService.notification.config;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    // core-spa(RabbitMqConfig)와 이름을 반드시 일치시켜야 한다. 두 프로젝트가
    // 서로 다른 배포 단위라 상수를 공유하지 않으므로 문자열로 중복 선언한다.
    public static final String PAYMENT_EXCHANGE = "payment.exchange";
    public static final String PAYMENT_CONFIRMED_QUEUE = "payment.confirmed.queue";
    public static final String PAYMENT_CONFIRMED_ROUTING_KEY = "payment.confirmed";
    public static final String PAYMENT_FAILED_QUEUE = "payment.failed.queue";
    public static final String PAYMENT_FAILED_ROUTING_KEY = "payment.failed";

    // core-spa(RabbitMqConfig)와 이름·인자를 반드시 일치시켜야 한다 — 인자가 하나라도
    // 다르면 RabbitMQ가 큐 재선언을 406 PRECONDITION_FAILED로 거부한다.
    public static final String DLX_EXCHANGE = "payment.dlx";

    // 프로듀서가 먼저 선언해두지만, 워커가 프로듀서보다 먼저 뜨는 경우에도
    // @RabbitListener가 큐를 찾을 수 있도록 컨슈머 쪽에서도 동일하게 선언한다.
    // (RabbitAdmin의 선언은 멱등적이라 이미 있으면 그대로 무해하다)
    @Bean
    public TopicExchange paymentExchange() {
        return new TopicExchange(PAYMENT_EXCHANGE);
    }

    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue paymentConfirmedQueue() {
        return QueueBuilder.durable(PAYMENT_CONFIRMED_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", PAYMENT_CONFIRMED_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue paymentConfirmedDlq() {
        return QueueBuilder.durable(PAYMENT_CONFIRMED_QUEUE + ".dlq").build();
    }

    @Bean
    public Binding paymentConfirmedDlqBinding(Queue paymentConfirmedDlq, DirectExchange dlxExchange) {
        return BindingBuilder.bind(paymentConfirmedDlq).to(dlxExchange).with(PAYMENT_CONFIRMED_QUEUE + ".dlq");
    }

    @Bean
    public Queue paymentFailedQueue() {
        return QueueBuilder.durable(PAYMENT_FAILED_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", PAYMENT_FAILED_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue paymentFailedDlq() {
        return QueueBuilder.durable(PAYMENT_FAILED_QUEUE + ".dlq").build();
    }

    @Bean
    public Binding paymentFailedDlqBinding(Queue paymentFailedDlq, DirectExchange dlxExchange) {
        return BindingBuilder.bind(paymentFailedDlq).to(dlxExchange).with(PAYMENT_FAILED_QUEUE + ".dlq");
    }

    @Bean
    public Binding paymentConfirmedBinding(Queue paymentConfirmedQueue, TopicExchange paymentExchange) {
        return BindingBuilder.bind(paymentConfirmedQueue).to(paymentExchange).with(PAYMENT_CONFIRMED_ROUTING_KEY);
    }

    @Bean
    public Binding paymentFailedBinding(Queue paymentFailedQueue, TopicExchange paymentExchange) {
        return BindingBuilder.bind(paymentFailedQueue).to(paymentExchange).with(PAYMENT_FAILED_ROUTING_KEY);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        return factory;
    }

    // 프로듀서가 메시지에 실어보내는 __TypeId__ 헤더는
    // "com.bookService.core.domain.payment.PaymentEventMessage" (core-spa 쪽 클래스)라서
    // 이 프로젝트에는 존재하지 않는 클래스다. TypePrecedence를 INFERRED로 두면
    // 그 헤더를 무시하고 @RabbitListener 메서드의 파라미터 타입으로만 역직렬화한다.
    @Bean
    public MessageConverter jsonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
