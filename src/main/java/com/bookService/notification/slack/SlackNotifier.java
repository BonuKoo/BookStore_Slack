package com.bookService.notification.slack;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * projectRabbitMq step11의 SlackNotifier 패턴(chat.postMessage + 봇 토큰)을 재사용하되,
 * WebClient.block() 대신 JDK 내장 java.net.http.HttpClient의 동기 send()를 사용한다.
 * (플랜 문서의 지적: block()은 타임아웃이 없으면 스레드가 무한정 묶일 수 있다 —
 *  여기서는 connectTimeout + HttpRequest.timeout을 명시해 그 문제를 없앤다)
 */
@Slf4j
@Component
public class SlackNotifier {

    private final String apiToken;
    private final String channelId;
    private final HttpClient httpClient;

    public SlackNotifier(
            @Value("${slack.api-token}") String apiToken,
            @Value("${slack.channel-id}") String channelId) {
        this.apiToken = apiToken;
        this.channelId = channelId;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public void sendSlackNotification(String message) {
        String encodedText = URLEncoder.encode(message, StandardCharsets.UTF_8);
        String encodedChannel = URLEncoder.encode(channelId, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://slack.com/api/chat.postMessage?channel=" + encodedChannel
                        + "&text=" + encodedText))
                .header("Authorization", "Bearer " + apiToken)
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(5))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || response.body().contains("\"ok\":false")) {
                log.warn("Slack 알림 실패: status={}, body={}", response.statusCode(), response.body());
            } else {
                log.info("Slack 알림 전송 완료: {}", message);
            }
        } catch (Exception e) {
            // Phase 3 범위: 재시도/DLQ 없이 로그만 남긴다 (신뢰성 보강은 Phase 4)
            log.error("Slack 알림 전송 중 오류 발생", e);
        }
    }
}
