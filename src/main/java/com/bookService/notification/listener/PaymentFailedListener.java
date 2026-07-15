package com.bookService.notification.listener;

import com.bookService.notification.config.RabbitMqConfig;
import com.bookService.notification.dto.PaymentEventMessage;
import com.bookService.notification.slack.SlackNotifier;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentFailedListener {

    private final SlackNotifier slackNotifier;

    @RabbitListener(queues = RabbitMqConfig.PAYMENT_FAILED_QUEUE)
    public void onPaymentFailed(PaymentEventMessage message, Channel channel,
                                 @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        log.info("결제 실패 이벤트 수신: {}", message);

        Map<String, Object> payload = message.getPayload();
        String orderId = String.valueOf(payload.get("orderId"));
        String buyerName = String.valueOf(payload.get("buyerName"));
        String errorCode = String.valueOf(payload.get("errorCode"));
        String errorMessage = String.valueOf(payload.get("errorMessage"));

        String slackMessage = String.format(
                ":warning: 결제 실패: %s님 — %s (%s) [orderId=%s]",
                buyerName, errorMessage, errorCode, orderId
        );

        try {
            slackNotifier.sendSlackNotification(slackMessage);
            channel.basicAck(tag, false);
        } catch (Exception e) {
            log.error("Slack 알림 발송 실패 — DLQ 적재: orderId={}", orderId, e);
            channel.basicNack(tag, false, false);
        }
    }
}
