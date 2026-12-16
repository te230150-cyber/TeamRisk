package com.example.risk.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;



@Component
public class GeminiApiClient {

    private final RestClient restClient;

    @Value("${gemini.api.key}")
    private String apiKey;

    // 使用するGeminiモデル
    private static final String MODEL_NAME = "gemini-3.5-flash-lite";

    public GeminiApiClient(RestClient.Builder restClientBuilder) {

        // 学校のプロキシ設定
        Proxy proxy = new Proxy(
            Proxy.Type.HTTP,
            new InetSocketAddress("172.17.0.2", 80)
        );

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setProxy(proxy);

        // RestClientの初期化
        this.restClient = restClientBuilder
                .baseUrl("https://generativelanguage.googleapis.com/v1beta")
                .defaultHeader("Content-Type", "application/json")
                .requestFactory(factory)
                .build();
    }

    /**
     * プロンプトと画像データをGemini APIへ送信する
     *
     * @param prompt 指示や質問
     * @param imageBytes 画像のバイト配列
     * @param mimeType 画像のMIMEタイプ
     * @return APIからのレスポンス（JSON文字列）
     */
    public String sendImageAndPromptToGemini(
            String prompt, byte[] imageBytes, String mimeType) {

        // 1. 画像をBase64エンコード
        String base64Image =
                Base64.getEncoder().encodeToString(imageBytes);

        // 2. 画像データの構築
        Map<String, Object> inlineData = new HashMap<>();
        inlineData.put("mime_type", mimeType);
        inlineData.put("data", base64Image);

        Map<String, Object> inlineDataPart = new HashMap<>();
        inlineDataPart.put("inline_data", inlineData);

        // 3. プロンプトの構築
        Map<String, Object> textPart = new HashMap<>();
        textPart.put("text", prompt);

        // 4. コンテンツの構築
        Map<String, Object> content = new HashMap<>();
        content.put("parts", List.of(textPart, inlineDataPart));

        // 5. リクエストボディの構築
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("contents", List.of(content));

        // 6. APIリクエストの送信
        return sendImageToGemini(requestBody);
    }

    /**
     * リクエストボディをGemini APIへ送信する
     */
    public String sendImageToGemini(Map<String, Object> payload) {
        try {
            Map<String, Object> safePayload = new HashMap<>(
                Objects.requireNonNull(
                    payload, "payload must not be null"
                )
            );

            // Google検索機能を追加
            //safePayload.putIfAbsent("tools", List.of(
              //  Map.of("google_search", Map.of())
            //));

            return restClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/models/{model}:generateContent")
                            .queryParam("key", apiKey)
                            .build(MODEL_NAME))
                    .body(safePayload)
                    .retrieve()
                    .body(String.class);

        } catch (RestClientException e) {
            throw new RuntimeException(
                "Google Gemini APIとの通信に失敗しました。", e
            );
        }
    }
}