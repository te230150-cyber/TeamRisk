package com.example.risk.client;

// import java.util.Base64;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.google.genai.Client;
import com.google.genai.types.Blob;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GoogleSearch;
import com.google.genai.types.GoogleMaps;
import com.google.genai.types.Part;
import com.google.genai.types.ThinkingConfig;
import com.google.genai.types.Tool;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GeminiApiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiApiClient.class);

    private final Client client;

    // 通常のAPI呼び出し用（検索なし）
    private final GenerateContentConfig normalConfig = GenerateContentConfig.builder()
            .thinkingConfig(
                    ThinkingConfig.builder()
                            .thinkingBudget(1024)
                            .build())
            .build();

    // 撮影場所推定用（Google Searchあり）
    private final GenerateContentConfig searchConfig = GenerateContentConfig.builder()
            .thinkingConfig(
                    ThinkingConfig.builder()
                            .thinkingBudget(1024)
                            .build())
            .tools(List.of(
                    Tool.builder()
                            .googleSearch(
                                    GoogleSearch.builder().build())
                            .build()))
            .build();

    // Google Maps検索用
    private final GenerateContentConfig mapsConfig = GenerateContentConfig.builder()
            .thinkingConfig(
                    ThinkingConfig.builder()
                            .thinkingBudget(1024)
                            .build())
            .tools(List.of(
                    Tool.builder()
                            .googleMaps(
                                    GoogleMaps.builder().build())
                            .build()))
            .build();

    public GeminiApiClient(@Value("${GEMINIAPIKEY}") String api_key) {
        // プロキシ設定の確認
        System.out.println("【プロキシ設定確認】");
        System.out.println("HTTP Host: " + System.getProperty("http.proxyHost"));
        System.out.println("HTTP Port: " + System.getProperty("http.proxyPort"));
        System.out.println("HTTPS Host: " + System.getProperty("https.proxyHost"));
        System.out.println("HTTPS Port: " + System.getProperty("https.proxyPort"));
        this.client = Client.builder()
                .apiKey(api_key)
                .build();
    }

    public String sendImageToGemini(Object payload) {
        log.debug("ダミー Gemini API を呼び出します。payloadType={}",
                payload != null ? payload.getClass().getSimpleName() : "null");

        // 動作確認用のダミー応答
        return """
                推定困難
                直接確認できる情報: 建物外観と道路標識の一部が写っているが、市区町村を特定できる固有名詞は判別できない。
                推測: 都市部の幹線道路沿いの可能性があるが、根拠が不十分。
                """;
    }

    public String generate_text(String pormpt) {
        try {
            GenerateContentResponse response = client.models.generateContent("gemini-3.5-flash-lite", pormpt,
                    normalConfig);
            return response.text();
        } catch (Exception e) {
            log.error("API呼び出しに失敗", e);
            return "";
        }
    }

    public String generate_text_image(String pormpt, byte[] image, String mine_type, SearchMode searchMode) {
        try {
            Part part_text = Part.fromText(pormpt);
            Part part_image = Part.builder()
                    .inlineData(
                            Blob.builder()
                                    .mimeType(mine_type)
                                    .data(image)
                                    .build())
                    .build();
        Content content = Content.builder()
        .parts(List.of(part_text,part_image))
        .build();

           // 検索モードに応じてConfigを切り替える
        GenerateContentConfig selectedConfig = switch (searchMode) {
            case NONE -> normalConfig;
            case GOOGLE_SEARCH -> searchConfig;
            case GOOGLE_MAPS -> mapsConfig;
           // 検索情報の確認
           };
        GenerateContentResponse response = client.models.generateContent("gemini-3.5-flash-lite", content, selectedConfig);
        System.out.println("【検索モード】" + searchMode);
        response.candidates().ifPresent(candidates -> {
            candidates.forEach(candidate -> {
                System.out.println(candidate.groundingMetadata());
            });
        });

        return response.text();

    } catch (Exception e) {
        throw new RuntimeException("API呼び出しに失敗しました", e);
    }
}

    // 検索有無の指定がない場合は検索しない
    public String generate_text_image(
            String pormpt,
            byte[] image,
            String mine_type) {

        return generate_text_image(
                pormpt,
                image,
                mine_type,
                SearchMode.NONE);
    }

    public enum SearchMode {
        NONE,
        GOOGLE_SEARCH,
        GOOGLE_MAPS

    }

}