package com.bookService.notification.listener;

import com.bookService.notification.config.RabbitMqConfig;
import com.bookService.notification.dto.PaymentEventMessage;
import com.bookService.notification.slack.SlackNotifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentConfirmedListener {

    private final SlackNotifier slackNotifier;

    @RabbitListener(queues = RabbitMqConfig.PAYMENT_CONFIRMED_QUEUE)
    public void onPaymentConfirmed(PaymentEventMessage message) {
        log.info("결제 확정 이벤트 수신: {}", message);

        Map<String, Object> payload = message.getPayload();
        String orderId = String.valueOf(payload.get("orderId"));
        String buyerName = String.valueOf(payload.get("buyerName"));
        String orderName = String.valueOf(payload.get("orderName"));
        String totalAmount = String.valueOf(payload.get("totalAmount"));

        int itemCount = 0;
        Object items = payload.get("items");
        if (items instanceof List<?> list) {
            itemCount = list.size();
        }

        String slackMessage = String.format(
                ":moneybag: 결제 확정: %s님 — %s (총 %s원, %d개 판매자 항목) [orderId=%s]",
                buyerName, orderName, totalAmount, itemCount, orderId
        );

        slackNotifier.sendSlackNotification(slackMessage);
    }
}
