package com.example.risk.client;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import org.springframework.beans.factory.annotation.Autowire;


public class GeminiApiClientTest {

    private GeminiApiClient geminiApiClient;

    private MockRestServiceServer mockServer;


    private static final String API_URL =
        "https://generativelanguage.googleapis.com/v1beta"
        + "/models/gemini-3.5-flash-lite:generateContent"
        + "?key=test-api-key";

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
            .baseUrl(
                "https://generativelanguage.googleapis.com/v1beta")
            .defaultHeader("Content-Type", "application/json");

        // Mockサーバーの設定
        mockServer = MockRestServiceServer
            .bindTo(builder)
            .build();

        // テスト対象の初期化
        geminiApiClient = new GeminiApiClient(
            builder.build(),
            "test-api-key"
        );
    }

    // API通信成功
    @Test
    void API通信_正常系() {

        String response = "{\"result\":\"success\"}";

        mockServer.expect(requestTo(API_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentType(
                MediaType.APPLICATION_JSON))
            .andRespond(withSuccess(
                response, MediaType.APPLICATION_JSON));

        String result = geminiApiClient.sendImageToGemini(
            Map.of("contents", "test")
        );

        assertEquals(response, result);

        mockServer.verify();
    }

    // プロンプトと画像の送信
    @Test
    void 画像送信_正常系() {

        byte[] imageBytes = {1, 2, 3};

        mockServer.expect(requestTo(API_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath(
                "$.contents[0].parts[0].text")
                .value("画像を分析してください"))
            .andExpect(jsonPath(
                "$.contents[0].parts[1].inline_data.mime_type")
                .value("image/jpeg"))
            .andExpect(jsonPath(
                "$.contents[0].parts[1].inline_data.data")
                .value("AQID"))
            .andRespond(withSuccess(
                "{\"result\":\"success\"}",
                MediaType.APPLICATION_JSON));

        String result =
            geminiApiClient.sendImageAndPromptToGemini(
                "画像を分析してください",
                imageBytes,
                "image/jpeg"
            );

        assertEquals("{\"result\":\"success\"}", result);

        mockServer.verify();
    }

    // APIサーバーエラー
    @Test
    void API通信_異常系() {

        mockServer.expect(requestTo(API_URL))
            .andRespond(withServerError());

        RuntimeException exception = assertThrows(
            RuntimeException.class,
            () -> geminiApiClient.sendImageToGemini(
                Map.of("contents", "test"))
        );

        assertEquals(
            "Google Gemini APIとの通信に失敗しました。",
            exception.getMessage()
        );

        mockServer.verify();
    }

    // リクエストボディがnull
    @Test
    void リクエストボディ未指定_異常系() {

        NullPointerException exception = assertThrows(
            NullPointerException.class,
            () -> geminiApiClient.sendImageToGemini(null)
        );

        assertEquals(
            "payload must not be null",
            exception.getMessage()
        );

        mockServer.verify();
    }
}