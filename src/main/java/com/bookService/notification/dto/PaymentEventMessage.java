package com.bookService.notification.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * core-spa(프로듀서)가 발행하는 PaymentEventMessage 봉투와 동일한 형태를
 * 컨슈머 쪽에서 독립적으로 정의한 것이다.
 *
 * 두 프로젝트가 별도 배포 단위(PC1/PC3)이므로 클래스를 공유하지 않고
 * JSON 계약(스키마)만 맞춘다 — payload/metadata 안의 필드 이름은
 * core-spa의 PaymentStatusUpdateRepository#buildSuccessMessage /
 * buildFailureMessage 와 반드시 일치해야 한다.
 */
@Data
@NoArgsConstructor
public class PaymentEventMessage {

    private String messageType; // PAYMENT_CONFIRMATION_SUCCESS | PAYMENT_CONFIRMATION_FAILURE
    private Map<String, Object> payload;
    private Map<String, Object> metadata;
}
