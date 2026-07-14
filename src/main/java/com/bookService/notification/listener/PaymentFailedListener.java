package com.bookService.notification.listener;

import com.bookService.notification.config.RabbitMqConfig;
import com.bookService.notification.dto.PaymentEventMessage;
import com.bookService.notification.slack.SlackNotifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentFailedListener {

    private final SlackNotifier slackNotifier;

    @RabbitListener(queues = RabbitMqConfig.PAYMENT_FAILED_QUEUE)
    public void onPaymentFailed(PaymentEventMessage message) {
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

        slackNotifier.sendSlackNotification(slackMessage);
    }
}
