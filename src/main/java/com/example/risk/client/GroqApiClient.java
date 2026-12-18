// package com.example.risk.client;

// import java.lang.reflect.Array;
// import java.net.URI;
// import java.net.http.HttpClient;
// import java.net.http.HttpRequest;
// import java.net.http.HttpResponse;
// import java.util.Base64;

// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.stereotype.Component;

// import com.fasterxml.jackson.databind.JsonNode;
// import com.fasterxml.jackson.databind.ObjectMapper;
// import com.fasterxml.jackson.databind.node.ArrayNode;
// import com.fasterxml.jackson.databind.node.ObjectNode;
// import com.google.genai.types.GenerateContentResponse;

// @Component
// public class GroqApiClient {
//     private final String API_URL = "https://api.groq.com/openai/v1/chat/completions";
//     private final String MODEL = "qwen/qwen3.8-27";

//     private final String apikey;
//     private final HttpClient http_client;
//     private final ObjectMapper mapper;

//     public GroqApiClient(
//         @Value("${TEST_KEY}") String apikey,
//         ObjectMapper mapper
//     ) {
//         this.apikey = apikey;
//         this.mapper = mapper;
//         this.http_client = HttpClient.newHttpClient();
//     }



//     public String generate_text(String prompt) throws Exception {

//         ObjectNode body = createBody(prompt);

//         return execute(body);
//     }


//     public String generate_text_image(
//             String prompt,
//             byte[] image,
//             String mimeType) throws Exception {

//         ObjectNode body = createBody(prompt);

//         // 画像をBase64に変換
//         String base64 = Base64.getEncoder()
//                 .encodeToString(image);

//         String imageUrl =
//                 "data:" + mimeType + ";base64," + base64;

//         // content配列に画像を追加
//         ArrayNode content = (ArrayNode) body
//                 .path("messages")
//                 .path(0)
//                 .path("content");

//         ObjectNode imageContent = content.addObject();

//         imageContent.put("type", "image_url");

//         imageContent.putObject("image_url")
//                 .put("url", imageUrl);

//         return execute(body);
//     }

//     private ObjectNode createBody(String prompt) {

//         ObjectNode body = mapper.createObjectNode();

//         body.put("model", MODEL);

//         ArrayNode messages = body.putArray("messages");

//         ObjectNode message = messages.addObject();
//         message.put("role", "user");

//         ArrayNode content = message.putArray("content");

//         content.addObject()
//                 .put("type", "text")
//                 .put("text", prompt);

//         return body;
//     }
        

//     private String execute(ObjectNode body) throws Exception {

//         HttpRequest request = HttpRequest.newBuilder()
//                 .uri(URI.create(API_URL))
//                 .header("Authorization", "Bearer " + apiKey)
//                 .header("Content-Type", "application/json")
//                 .POST(HttpRequest.BodyPublishers.ofString(
//                         mapper.writeValueAsString(body)))
//                 .build();

//         HttpResponse<String> response = http_client.send(
//                 request,
//                 HttpResponse.BodyHandlers.ofString()
//         );

//         if (response.statusCode() != 200) {
//             throw new RuntimeException(
//                     "Groq API Error: " + response.statusCode()
//                     + " " + response.body()
//             );
//         }

//         JsonNode json = mapper.readTree(response.body());

//         JsonNode result = json.path("choices")
//                 .path(0)
//                 .path("message")
//                 .path("content");

//         if (!result.isTextual()) {
//             throw new IllegalStateException(
//                     "Groq APIのレスポンス形式が不正です"
//             );
//         }

//         return result.asText();
//     }


// }
