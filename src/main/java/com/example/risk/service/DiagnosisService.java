package com.example.risk.service;

import com.example.risk.client.GeminiApiClient;
import com.example.risk.model.DiagnosisForm;
import com.example.risk.model.DiagnosisResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.Buffer;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.awt.Image;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.text.ChangedCharSetException;


@Service
public class DiagnosisService {

    /**
    * JobStatus
    */
    private enum JobStatus {
        WAITING,
        COMPLETE,
        ERROR
    }

    // private static final Logger log = LoggerFactory.getLogger(DiagnosisService.class);
    // private static final long TIMEOUT_SECONDS = 120L; // 設計書 7.3.1: 120秒タイムアウト

    private Cache<String, DiagnosisResult> diagnosis_result = Caffeine.newBuilder()
                                                                .build();

    private Cache<String, JobStatus> diagnosis_status = Caffeine.newBuilder()
                                                        .expireAfterWrite(Duration.ofMinutes(10))
                                                                .removalListener((key, value, cause) -> {
                                                                    if(cause == RemovalCause.EXPIRED){
                                                                        diagnosis_result.invalidate((String)key);
                                                                    }
                                                                })
                                                        .build();
    

    // プロンプトv2.0.txt の指示文[cite: 9]
    private static final String LOCATION_ESTIMATION_PROMPT = """
            写真が撮影された場所を推定し、その根拠を説明してください。

            画像から直接確認できる情報と、AIの知識による推測を区別してください。

            推定した場所について、画像内の具体的な特徴と一致する根拠を示してください。画像から確認できない施設名や周辺環境を、確認済みの事実として扱わないでください。

            根拠が不十分な場合は「推定困難」と回答してください。
            """;

    private final GeminiApiClient geminiApiClient;
    // private final RiskScoringService riskScoringService;

    //public DiagnosisService(GeminiApiClient geminiApiClient, RiskScoringService riskScoringService) {
    public DiagnosisService(GeminiApiClient geminiApiClient) {
        this.geminiApiClient = geminiApiClient;
    //    this.riskScoringService = riskScoringService;
    }

    /**
     * 画像診断を実行する（通常診断／学習用画像診断共通）
     */
    @Async 
    public void execute(String jobId, byte[] image_bytes, String mime_type) {
        // 1. 入力チェック（設計書 5.3・7.3.2）

        diagnosis_status.put(jobId, JobStatus.WAITING);

        try{

            byte[] clean_image = image_preprocess(image_bytes, mime_type);
            
            CompletableFuture<String> prediction = CompletableFuture.supplyAsync(()-> {
                String result = geminiApiClient.generate_text_image("この画像の撮影位置を特定してください", clean_image, mime_type);
                return result;
            });
            
            CompletableFuture<String> evidence  = CompletableFuture.supplyAsync(()-> {
                String result = geminiApiClient.generate_text_image("この画像から撮影位置の特定に役立つ根拠をを分析してください。出力は箇条書きで5つお願いします。", clean_image, mime_type);
                return result;
            });
            
            String prediction_result = prediction.join();
            String evidence_result = evidence.join();
            
            
            
            String verification_result  = geminiApiClient.generate_text_image(
                "以下の撮影位置の推測結果と根拠分析結果について、元画像と照らし合わせながら整合性を検証してください。\r\n" +
                "検証方法は任せます。\r\n" +
                "矛盾点や別の可能性も考慮し、最も妥当な撮影位置を判断してください。/r/n", clean_image, mime_type);
                
                DiagnosisResult final_report = response_create(image_bytes, mime_type, prediction_result, evidence_result, verification_result);
                
                diagnosis_seve(jobId, final_report);
                
               DiagnosisResult result = getResult(jobId);

                diagnosis_status.put(jobId, JobStatus.COMPLETE);

        }catch(Exception e){
            e.printStackTrace();
            diagnosis_status.put(jobId, JobStatus.ERROR);
        }
                
                

        // メモリ上の一時保持データ（終了時に必ず破棄）
        //byte[] tempImageBuffer = resolvedImageBytes;
        //String tempAnalysisRaw = null;

        // try {
        //     // 2. 120秒タイムアウト制御付きで Gemini API 呼び出し（画像解析・撮影場所推定）
        //     byte[] imageToSend = tempImageBuffer;
        //     CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
        //         String base64Image = Base64.getEncoder().encodeToString(imageToSend);
        //         Object payload = buildGeminiPayload(base64Image, mimeType, LOCATION_ESTIMATION_PROMPT);
        //         return geminiApiClient.sendImageToGemini(payload);
        //     });

        //     tempAnalysisRaw = future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

        //     // 3. 解析・推定結果の整形と危険度判定（設計書 6.1〜6.3, 6.6, 6.7）
        //     return buildDiagnosisResult(tempAnalysisRaw);

        // } catch (TimeoutException e) {
        //     log.error("診断処理がタイムアウト（{}秒）しました。", TIMEOUT_SECONDS);
        //     throw new IllegalStateException("診断処理がタイムアウトしました。もう一度お試しください。", e); // 設計書 7.3.2[cite: 8]
        // } catch (InterruptedException e) {
        //     Thread.currentThread().interrupt();
        //     log.error("診断処理が中断されました。", e);
        //     throw new IllegalStateException("画像の解析に失敗しました。", e);
        // } catch (ExecutionException e) {
        //     log.error("外部API連携または画像解析中にエラーが発生しました。", e.getCause());
        //     throw new IllegalStateException("画像の解析に失敗しました。", e.getCause()); // 設計書 7.3.2[cite: 8]
        // } finally {
        //     // 4. 正常終了・異常終了・タイムアウトに関わらず一時データを削除[cite: 8]
        //     tempImageBuffer = null;
        //     tempAnalysisRaw = null;
        //     log.info("画像診断処理を終了し、一時データを破棄しました。");
        // }

        

    }

    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024; // 10MB

    private byte[] image_preprocess(byte[] image_bytes, String mime_type) {
        if (image_bytes == null || image_bytes.length == 0) {
            throw new IllegalArgumentException("診断対象の画像を選択してください。");
        }
        if (!"image/jpeg".equals(mime_type) && !"image/png".equals(mime_type)) {
            throw new IllegalArgumentException("JPEGまたはPNG形式の画像を選択してください。");
        }
        if (image_bytes.length > MAX_IMAGE_BYTES) {
        throw new IllegalArgumentException("10MB以下の画像を選択してください。");
        }

        String format = mime_type.substring(mime_type.indexOf("/")+1);

        try{
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(image_bytes));
            ByteArrayOutputStream byte_output = new ByteArrayOutputStream();
            ImageIO.write(image, format, byte_output);

            byte[] cleanedBytes = byte_output.toByteArray();
            return cleanedBytes;
        }catch(IOException e) {
            throw new IllegalStateException(e);
        }

    }

    private DiagnosisResult response_create(byte[] image_bytes, String mime_type, String prediction_result, String evidence_result, String verification_result){
        String formattingPrompt = """
            以下の分析結果を統合し、撮影画像の診断結果をJSON形式で出力してください。

            新たな推測や調査は行わず、提供された分析結果に含まれる情報のみを使用してください。

            【出力形式】
            {
            "image": null,
            "location": "推定撮影場所",
            "rank": "A",
            "risk": [
                "検出されたリスク1",
                "検出されたリスク2"
            ]
            }

            【ルール】

            1. JSON以外の文章は出力しないでください。
            2. locationには、撮影位置推測結果に基づく最も可能性が高い撮影場所を記載してください。
            3. 撮影場所を推定できない場合はnullとしてください。
            4. 撮影位置推測結果に「推測困難」と記載されている場合は、locationを「推測困難」としてください。
            5. rankは危険度に応じてA、B、Cのいずれかとしてください。
            6. rankの判定には、事前に定義された危険度基準を使用してください。
            7. riskには、3つの分析結果から検出されたリスクをすべて抽出し、文字列の配列として格納してください。
            9. rankとriskは区別して判定してください。rankがCであっても、検出されたリスクがあればriskに格納してください。
            10. 根拠のない情報を追加しないでください。
            11. imageは必ずnullとしてください。
            12. JSONのキー名とデータ型は指定された形式を厳守してください。

            【riskの抽出ルール】

            1. riskには、撮影場所の特定に使用された根拠や手がかりを文字列の配列として格納すること。
            2. 撮影位置推測結果、根拠分析結果、整合性確認結果のすべてを確認し、場所の特定に利用された情報を抽出すること。
            3. 建物、看板、道路、標識、周辺施設、地形、景観、構造物など、場所の特定に使用された情報を簡潔に記載すること。
            4. 詳細な説明や分析過程は記載せず、「建物の看板」「道路の形状」「周辺施設」など、どのような情報が使われたのかを短い表現で記載すること。
            5. 同じ種類の根拠は重複させず、まとめて記載すること。
            6. 分析結果に記載されていない根拠を追加しないこと。
            7. 根拠が確認できない場合に限り、空配列 [] とすること。

            【撮影位置推測結果】
            %s

            【根拠分析結果】
            %s

            【整合性確認結果】
            %s
            """.formatted(
                prediction_result,
                evidence_result,
                verification_result
            );

        String final_report = geminiApiClient.generate_text(formattingPrompt);
        ObjectMapper mapper = new ObjectMapper();
        
        try{
            ObjectNode json = (ObjectNode)mapper.readTree(final_report);
            String base64_image = Base64.getEncoder().encodeToString(image_bytes);
            String image =  "data:" + mime_type + ";base64," + base64_image;
            json.put("image", image);
            
            DiagnosisResult result = mapper.readValue(json.toString(), DiagnosisResult.class);
            return result;
        }catch(Exception e) {
            throw new RuntimeException("ジェイソンの変換に失敗しました。", e);
        }
    }

    private void diagnosis_seve(String job_id, DiagnosisResult result){
        diagnosis_result.put(job_id, result);
    }

    public String getStatus(String job_id){
        JobStatus status = diagnosis_status.getIfPresent(job_id);
        if(status == null){
            return "NOT_FOUND";
        }
        return status.name();
    }

    public DiagnosisResult getResult(String job_id){
        return diagnosis_result.getIfPresent(job_id);
    }


    private Object buildGeminiPayload(String base64Data, String mimeType, String prompt) {
        // Gemini REST API (generateContent) 向けのペイロード構造[cite: 8, 9]
        return java.util.Map.of(
                "contents", List.of(
                        java.util.Map.of(
                                "parts", List.of(
                                        java.util.Map.of("text", prompt),
                                        java.util.Map.of(
                                                "inline_data", java.util.Map.of(
                                                        "mime_type", mimeType,
                                                        "data", base64Data
                                                )
                                        )
                                )
                        )
                )
        );
    }

    // private DiagnosisResult buildDiagnosisResult(String rawResponse) {
    //     // TODO: Geminiレスポンスから「判定結果・推定場所・推定根拠・検出要因」を抽出するパーサーと連携[cite: 8]
    //     List<String> detectedFactors = List.of();
    //     boolean prefectureEstimated = false;
    //     boolean municipalityEstimated = false;

    //     RiskScoringService.ScoringOutcome outcome = riskScoringService.calculate(
    //             detectedFactors, prefectureEstimated, municipalityEstimated
    //     );

    //     DiagnosisResult result = new DiagnosisResult();
    //     result.setEstimationStatus(municipalityEstimated ? "判定可能" : "推定困難"); // 設計書 6.2[cite: 8]
    //     result.setEstimatedLocation(municipalityEstimated ? "推定された市区町村" : "推定困難");
    //     result.setEstimationBasis(rawResponse != null ? rawResponse : "根拠不足のため推定困難");
    //     result.setDetectedFactors(outcome.factors());
    //     result.setTotalScore(outcome.totalScore());
    //     result.setRiskLevel(outcome.riskLevel());
    //     result.setJudgmentReason(outcome.reason());
    //     return result;
    // }
}
