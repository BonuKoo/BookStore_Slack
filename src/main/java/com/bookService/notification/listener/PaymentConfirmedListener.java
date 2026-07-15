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
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentConfirmedListener {

    private final SlackNotifier slackNotifier;

    @RabbitListener(queues = RabbitMqConfig.PAYMENT_CONFIRMED_QUEUE)
    public void onPaymentConfirmed(PaymentEventMessage message, Channel channel,
                                    @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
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

        try {
            slackNotifier.sendSlackNotification(slackMessage);
            channel.basicAck(tag, false);
        } catch (Exception e) {
            // 과거 이슈: 이 예외를 삼키지 않고 auto-ack 모드로 두면 브로커가 무한 재전달하는
            // 루프에 빠졌다(실사례: Slack 토큰 오류로 5만+회 재전달). manual nack(requeue=false)로
            // 즉시 DLQ에 적재해 무한 루프를 원천 차단한다.
            log.error("Slack 알림 발송 실패 — DLQ 적재: orderId={}", orderId, e);
            channel.basicNack(tag, false, false);
        }
    }
}
