package com.example.risk.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

@Component
public class GeminiApiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiApiClient.class);

    private final RestClient restClient;

    @Value("${gemini.api.key}")
    private String apiKey;

    // 最新のFlashモデル
    private static final String MODEL_NAME = "gemini-3.5-flash-lite";

    // リトライ設定（503 / 429 などの一時的エラー用）
    private static final int MAX_RETRIES = 3;
    private static final long INITIAL_BACKOFF_MS = 1000L;
    private static final long MAX_JITTER_MS = 300L;

    public GeminiApiClient(RestClient.Builder restClientBuilder) {
        // プロキシ設定（学校の環境に合わせてIPやポートを変更してください）
        Proxy proxy = new Proxy(
                Proxy.Type.HTTP,
                new InetSocketAddress("172.17.0.2", 80)
        );

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setProxy(proxy);

        // コンストラクタ内でRestClientにプロキシを適用してビルド
        this.restClient = restClientBuilder
                .baseUrl("https://generativelanguage.googleapis.com/v1beta")
                .defaultHeader("Content-Type", "application/json")
                .requestFactory(factory)
                .build();
    }

    /**
     * 日本語のプロンプトと画像データをGemini APIへ送信する
     *
     * @param prompt     日本語の指示や質問プロンプト
     * @param imageBytes 送信する画像のバイト配列（PNGやJPEGなど）
     * @param mimeType   画像のMIMEタイプ（例: "image/jpeg", "image/png"）
     * @return APIからのレスポンス（JSON文字列）
     */
    public String sendImageAndPromptToGemini(String prompt, byte[] imageBytes, String mimeType) {
        Objects.requireNonNull(imageBytes, "imageBytes must not be null");

        // 1. 画像をBase64エンコード
        String base64Image = Base64.getEncoder().encodeToString(imageBytes);

        // 2. 型安全にMapを構築
        Map<String, Object> inlineData = new HashMap<>();
        inlineData.put("mime_type", mimeType);
        inlineData.put("data", base64Image);

        Map<String, Object> inlineDataPart = new HashMap<>();
        inlineDataPart.put("inline_data", inlineData);

        Map<String, Object> textPart = new HashMap<>();
        textPart.put("text", prompt);

        Map<String, Object> content = new HashMap<>();
        content.put("parts", List.of(textPart, inlineDataPart));

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("contents", List.of(content));

        // 3. リトライ付きでAPIリクエストを送信
        return executeWithRetry(() -> postGenerateContent(requestBody));
    }

    public String sendImageToGemini(Map<String, Object> payload) {
        Map<String, Object> safePayload = Objects.requireNonNull(payload, "payload must not be null");
        return executeWithRetry(() -> postGenerateContent(safePayload));
    }

    private String postGenerateContent(Map<String, Object> requestBody) {
        return restClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/models/{model}:generateContent")
                        .queryParam("key", apiKey)
                        .build(MODEL_NAME))
                .body(requestBody)
                .retrieve()
                .body(String.class);
    }

    private String executeWithRetry(Supplier<String> apiCall) {
        for (int attempt = 0; ; attempt++) {
            try {
                return apiCall.get();
            } catch (RestClientResponseException e) {
                int statusCode = e.getStatusCode().value();
                boolean isRetryable = isRetryableStatus(statusCode, e);

                if (!isRetryable || attempt >= MAX_RETRIES) {
                    String detail = buildErrorDetail(statusCode, e.getResponseBodyAsString());
                    log.error("Google Gemini API 呼び出し失敗: {}", detail, e);
                    throw new RuntimeException("Google Gemini APIとの通信に失敗しました。" + detail, e);
                }

                long sleepMs = computeBackoffMillis(attempt);
                log.warn(
                        "Google Gemini API が一時エラー (HTTP {}) を返しました。{}ms 後にリトライします（{}/{}回目）",
                        statusCode, sleepMs, attempt + 1, MAX_RETRIES
                );
                sleepQuietly(sleepMs);
            } catch (RestClientException e) {
                // タイムアウトや接続エラーなど、HTTPステータスが返らない通信例外
                if (attempt >= MAX_RETRIES) {
                    log.error("Google Gemini API との通信例外が発生しました", e);
                    throw new RuntimeException("Google Gemini APIとの通信に失敗しました。", e);
                }

                long sleepMs = computeBackoffMillis(attempt);
                log.warn(
                        "Google Gemini API との通信例外が発生しました。{}ms 後にリトライします（{}/{}回目）: {}",
                        sleepMs, attempt + 1, MAX_RETRIES, e.getMessage()
                );
                sleepQuietly(sleepMs);
            }
        }
    }

    private boolean isRetryableStatus(int statusCode, RestClientResponseException e) {
        return statusCode == 503
                || statusCode == 429
                || e instanceof HttpServerErrorException.ServiceUnavailable;
    }

    private long computeBackoffMillis(int attempt) {
        long exponential = INITIAL_BACKOFF_MS * (1L << attempt); // 1000ms -> 2000ms -> 4000ms
        long jitter = ThreadLocalRandom.current().nextLong(0, MAX_JITTER_MS + 1);
        return exponential + jitter;
    }

    private void sleepQuietly(long sleepMs) {
        try {
            Thread.sleep(Duration.ofMillis(sleepMs));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Google Gemini API リトライ待機中に割り込みが発生しました。", ie);
        }
    }

    private String buildErrorDetail(int statusCode, String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return " (HTTP " + statusCode + ")";
        }
        String trimmed = responseBody.length() > 500
                ? responseBody.substring(0, 500) + "..."
                : responseBody;
        return " (HTTP " + statusCode + ", body=" + trimmed + ")";
    }
}