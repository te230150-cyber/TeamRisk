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
// import com.google.genai.types.GoogleSearch;
// import com.google.genai.types.GoogleMaps;
import com.google.genai.types.Part;
import com.google.genai.types.ThinkingConfig;
// import com.google.genai.types.Tool;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GeminiApiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiApiClient.class);

    private final Client client;

    GenerateContentConfig config = GenerateContentConfig.builder()
                                    .thinkingConfig(
                                        ThinkingConfig.builder()
                                            .thinkingBudget(1024)
                                            .build())
                                    // .tools(List.of(
                                    //     Tool.builder()
                                    //         .googleSearch(
                                    //             GoogleSearch.builder()
                                    //             .build())
                                    //     .build(),
                                    //     Tool.builder()
                                    //         .googleMaps(
                                    //             GoogleMaps.builder()
                                    //             .build())
                                    //     .build()))
                                    .build();

    public GeminiApiClient(@Value("${GEMINIAPIKEY}") String api_key){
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

    public String generate_text(String pormpt){
        try{
            GenerateContentResponse response = client.models.generateContent("gemini-3.5-flash-lite", pormpt, config);
            return response.text();
        }catch(Exception e){
            log.error("API呼び出しに失敗",e);
            return "";
        }
    }

    public String generate_text_image(String pormpt,byte[] image,String mine_type){
        try{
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
            GenerateContentResponse response = client.models.generateContent("gemini-3.5-flash-lite", content, config);
            return response.text();
        }catch(Exception e){
            throw new RuntimeException("API呼び出しに失敗しました", e);
        }
    }

}