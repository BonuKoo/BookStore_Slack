# notification-worker

> core-spa의 **결제 확정(`payment.confirmed`) / 결제 실패(`payment.failed`) 이벤트를 구독**해,
> **Slack으로 알림**을 보내는 워커. 분산 결제 파이프라인([core-spa](https://github.com/BonuKoo/BookStore))의
> 알림 구성요소이며 PC3에 배포된다. DB도 완결 통지 발행도 없는 **소비 전용** 워커다.

---

## 역할 한눈에

```mermaid
flowchart LR
    EX{{"payment.exchange (topic)<br/>PC2 브로커"}}
    subgraph NW ["notification-worker · PC3"]
        LC[PaymentConfirmedListener]
        LF[PaymentFailedListener]
        SN[SlackNotifier<br/>JDK HttpClient]
    end
    EX -->|"payment.confirmed"| LC
    EX -->|"payment.failed"| LF
    LC --> SN
    LF --> SN
    SN -->|chat.postMessage| SLACK[Slack API]
```

`payment.confirmed`는 알림·재고차감·정산·장부 워커가 **각자 독립 소비**하는 팬아웃의 한 갈래다.

---

## 메시지 계약

| 구분 | 값 |
| :--- | :--- |
| 구독 큐 | `payment.confirmed.queue` (routing key `payment.confirmed`), `payment.failed.queue` (routing key `payment.failed`) |
| DLX / DLQ | `payment.dlx` (direct) + `payment.confirmed.queue.dlq`, `payment.failed.queue.dlq` |
| 확정 페이로드 | `payload{ orderId, buyerName, orderName, totalAmount, items[] }` |
| 실패 페이로드 | `payload{ orderId, buyerName, errorCode, errorMessage }` |

메시지 DTO는 core-spa와 클래스를 공유하지 않고 **JSON 스키마만 맞춘다**. payload 필드 이름은
core-spa의 `PaymentStatusUpdateRepository#buildSuccessMessage / buildFailureMessage`와 일치해야 한다.
프로듀서의 `__TypeId__` 헤더는 이 프로젝트에 없는 클래스라 타입 매퍼를 `INFERRED`로 둔다.
DLX/DLQ 인자는 core-spa·다른 워커의 선언과 **한 글자도 다르면 안 된다**(불일치 시 406 PRECONDITION_FAILED).

---

## 신뢰성 전략

- **Manual ACK** — auto-ack이 아니라 리스너가 직접 `basicAck`/`basicNack`한다. 과거 Slack 토큰 오류로
  **5만+ 회 무한 재전달**에 빠졌던 사고를 manual ack로 원천 차단한 것이 이 워커의 핵심 교훈이다.
- **DLX/DLQ 토폴로지** — 두 큐 모두 `payment.dlx` + `<큐>.dlq`로 dead-letter 배선이 선언돼 있다.
- **HTTP 타임아웃 명시** — Slack 호출은 WebClient.block() 대신 JDK `java.net.http.HttpClient`의 동기
  `send()`를 쓰되, `connectTimeout` + `HttpRequest.timeout`(각 5초)을 명시해 스레드가 무한정 묶이는
  것을 막는다.

---

## 기술 스택

| 구분 | 기술 |
| :--- | :--- |
| Language / Framework | Java 21, Spring Boot 3.4.8 |
| Messaging | RabbitMQ (Spring AMQP) — Manual ACK · DLX/DLQ |
| HTTP | JDK `java.net.http.HttpClient` (동기, 타임아웃 명시) — 별도 HTTP 의존성 없음 |
| Build | Gradle |

DB·JPA 의존성이 없다(소비 전용, 완결 통지 미발행).

---

## 설정 (Slack 자격증명)

`src/main/resources/application.yml`은 **git에 커밋되지 않는다**(`.gitignore`로 제외 — 토큰 노출 방지).
로컬/배포 시 아래 값을 직접 채워야 한다.

```yaml
slack:
  api-token: "xoxb-..."   # Bot User OAuth Token (chat:write 스코프)
  channel-id: "C..."      # 알림 채널 ID (봇을 채널에 초대해 둘 것)
```

발급 절차: https://api.slack.com/apps 에서 앱 생성 → OAuth & Permissions에서 Bot Token Scopes에
`chat:write` 추가 → 워크스페이스 설치 → 발급된 `xoxb-` 토큰과 채널 ID 입력.

---

## 로컬 실행

사전 조건: PC2 RabbitMQ(`192.168.0.6:5672`, vhost `core_vhost`) 가동 + 위 Slack 설정 완료.

```bash
# 기본 포트 8081
./gradlew bootRun

# 헬스체크
curl http://localhost:8081/actuator/health
```

---

## 프로젝트 구조

```
src/main/java/com/bookService/notification
├── config/RabbitMqConfig.java              # exchange·큐·DLX·Manual ACK 팩토리·타입 매퍼
├── listener/
│   ├── PaymentConfirmedListener.java       # payment.confirmed → Slack
│   └── PaymentFailedListener.java          # payment.failed → Slack
├── slack/SlackNotifier.java                # JDK HttpClient 기반 chat.postMessage
└── dto/PaymentEventMessage.java            # 수신 봉투 (확정·실패 공용)
```
