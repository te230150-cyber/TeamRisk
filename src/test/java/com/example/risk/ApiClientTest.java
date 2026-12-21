package com.example.risk;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestConstructor;

import com.example.risk.client.GeminiApiClient;
import com.example.risk.service.DiagnosisService;

@WebMvcTest(GeminiApiClient.class) 
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL) 
public class ApiClientTest {
    private final GeminiApiClient gemini_api_client;
    public ApiClientTest(GeminiApiClient gemini_api_client){
        this.gemini_api_client = gemini_api_client;

    }

    @BeforeAll
    static void setupProxy() {
        System.setProperty("https.proxyHost", "172.17.0.2");
        System.setProperty("https.proxyPort", "80");
    }

    @Test 
    void 日本語対応確認(){
        System.out.println(System.getProperty("file.encoding"));
        System.out.print("日本語で表示されていますか？");
    }

    @Test 
    void API_回答生成(){
        String result = gemini_api_client.generate_text("日本の首都は？");

        assertNotNull(result);
        assertFalse(result.isBlank());

        System.out.println("Geminiの応答:" + result);
    }

    @Test
    void API_文字と画像をリクエストに含める() throws Exception {
        Path path = Paths.get("test.jpeg");
        byte[] image_byte = Files.readAllBytes(path);

        String mime_type = "image/jpeg";

        String format = mime_type.substring(mime_type.indexOf("/")+1);

        byte[] cleaned_bytes;

        try{
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(image_byte));
            ByteArrayOutputStream byte_output = new ByteArrayOutputStream();
            ImageIO.write(image, format, byte_output);

             cleaned_bytes = byte_output.toByteArray();
        }catch(IOException e) {
            throw new IllegalStateException(e);
        }


        String result = gemini_api_client.generate_text_image("この画像の場所を推定してください。\r\n" + 
                                                                "画像内の文字列やランドマークを抽出し、\r\n" + 
                                                                "必要に応じてGoogle Searchを利用して候補地を絞り込んでください。 \r\n" +
                                                                "最後に候補地に順位をつけてください"
                                                                , cleaned_bytes, "image/jpeg");

        System.out.println(result);
    }
}
