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
import com.example.risk.client.GeminiApiClient.SearchMode;

import com.example.risk.model.RiskFactor;
import com.fasterxml.jackson.core.type.TypeReference;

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

    // private static final Logger log =
    // LoggerFactory.getLogger(DiagnosisService.class);
    // private static final long TIMEOUT_SECONDS = 120L; // 設計書 7.3.1: 120秒タイムアウト

    private Cache<String, DiagnosisResult> diagnosis_result = Caffeine.newBuilder()
            .build();

    private Cache<String, JobStatus> diagnosis_status = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(10))
            .removalListener((key, value, cause) -> {
                if (cause == RemovalCause.EXPIRED) {
                    diagnosis_result.invalidate((String) key);
                }
            })
            .build();

    // プロンプトv2.0.txt の指示文[cite: 9]
    private static final String LOCATION_ESTIMATION_PROMPT = """
            写真が撮影された場所を推定し、その根拠を説明してください。

            【推定ルール】
            ・画像内の文字、看板、施設名、建物、景観などを確認する。
            ・固有名詞が確認できた場合はGoogle Searchを利用する。
            ・検索結果から撮影場所の候補を調査する。
            ・検索結果と画像内の特徴を照合する。
            ・都道府県、市区町村、町名、番地の順に推定する。
            ・市区町村までの推定を基本目標とする。
            ・画像から直接確認できた情報と検索で得た情報を区別する。
            ・複数の候補がある場合は無理に一意に特定しない。
            ・根拠が不十分な場合は「推定困難」とする。
            ・点数計算および危険度判定は行わない。
            """;

    private static final String RISK_EXTRACTION_PROMPT = """
            この画像から撮影場所の特定に役立つ要因を抽出してください。

            【抽出ルール】
            ・画像から直接確認できる情報のみを抽出する。
            ・画像から確認できない情報を推測で補完しない。
            ・抽出する要因の数に制限を設けない。
            ・同一の情報を重複して抽出しない。
            ・撮影場所の推定は行わない。
            ・点数計算および危険度判定は行わない。

            【分類コード】
            PREFECTURE：都道府県名
            MUNICIPALITY：市区町村名
            PLACE_NAME：駅名・地名
            FACILITY：施設名
            SCHOOL：学校名
            ADDRESS：住所表記
            BUILDING：建物の特徴
            LANDSCAPE：景観・地形
            MONUMENT：記念碑・モニュメント
            OTHER：その他

            【出力形式】
            {
                "riskFactors": [
                    {
                        "category": "FACILITY",
                        "description": "画像から確認できた具体的な情報"
                    }
                ]
            }

            【出力制約】
            ・JSON以外の文章は出力しない。
            ・Markdownのコードブロックは使用しない。
            ・該当する要因が存在しない場合は空配列とする。
            ・categoryには定義された分類コードのみを使用する。
            """;
    private final GeminiApiClient geminiApiClient;
    private final RiskScoringService riskScoringService;

    public DiagnosisService(
            GeminiApiClient geminiApiClient,
            RiskScoringService riskScoringService) {

        this.geminiApiClient = geminiApiClient;
        this.riskScoringService = riskScoringService;
    }

    /**
     * 画像診断を実行する（通常診断／学習用画像診断共通）
     */
    @Async
    public void execute(String jobId, byte[] image_bytes, String mime_type) {
        // 1. 入力チェック（設計書 5.3・7.3.2）

        diagnosis_status.put(jobId, JobStatus.WAITING);

        try {

            byte[] clean_image = image_preprocess(image_bytes, mime_type);

            // API1撮影場所の推定（Google Searchあり）
            CompletableFuture<String> prediction = CompletableFuture.supplyAsync(() -> {
                return geminiApiClient.generate_text_image(
                        LOCATION_ESTIMATION_PROMPT,
                        clean_image,
                        mime_type,
                        SearchMode.GOOGLE_SEARCH);
            });

            // API2位置特定要因の抽出（検索なし）
            CompletableFuture<String> evidence = CompletableFuture.supplyAsync(() -> {
                return geminiApiClient.generate_text_image(
                        RISK_EXTRACTION_PROMPT,
                        clean_image,
                        mime_type,
                        SearchMode.NONE);
            });

            // API1とAPI2の処理完了を待機
            String prediction_result = prediction.join();
            String evidence_result = evidence.join();

            // デバッグ用
            System.out.println("【API① 撮影場所推定結果】");
            System.out.println(prediction_result);

            System.out.println("【API② 位置特定要因抽出結果】");
            System.out.println(evidence_result);

            // API③ 整合性検証用プロンプト
            // API③ 整合性検証用プロンプト
            String verificationPrompt = """
                    以下の分析結果と元画像を照合し、
                    撮影場所の整合性を検証してください。

                    【検証ルール】
                    ・撮影場所の推定結果と画像内の特徴を照合する。
                    ・位置特定要因に固有名詞が含まれる場合は、
                      その情報を基に撮影場所を再推定する。
                    ・API①が推定困難の場合でも再推定を行う。
                    ・Google Mapsを利用して候補地を検索する。
                    ・検索結果と元画像の特徴を照合する。
                    ・複数の候補地が存在する場合は、
                      根拠が不十分なまま一意に特定しない。
                    ・市区町村まで推定できない場合は、
                      「推定困難」とする。
                    ・画像から直接確認できた情報と検索結果を区別する。
                    ・点数計算および危険度判定は行わない。

                    【API① 撮影場所推定結果】
                    %s

                    【API② 位置特定要因抽出結果】
                    %s

                    """.formatted(prediction_result, evidence_result);

            // API3整合性検証の実行
            String verification_result = geminiApiClient.generate_text_image(
                    verificationPrompt,
                    clean_image,
                    mime_type,
                    SearchMode.GOOGLE_MAPS);

            System.out.println("【API③ 整合性検証結果】");
            System.out.println(verification_result);

            DiagnosisResult final_report = response_create(image_bytes, mime_type, prediction_result, evidence_result,
                    verification_result);

            

            ObjectMapper mapper = new ObjectMapper();

            diagnosis_seve(jobId, final_report);

            DiagnosisResult result = getResult(jobId);

            diagnosis_status.put(jobId, JobStatus.COMPLETE);

        } catch (Exception e) {
            e.printStackTrace();
            diagnosis_status.put(jobId, JobStatus.ERROR);
        }

        // メモリ上の一時保持データ（終了時に必ず破棄）
        // byte[] tempImageBuffer = resolvedImageBytes;
        // String tempAnalysisRaw = null;

        // try {
        // // 2. 120秒タイムアウト制御付きで Gemini API 呼び出し（画像解析・撮影場所推定）
        // byte[] imageToSend = tempImageBuffer;
        // CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
        // String base64Image = Base64.getEncoder().encodeToString(imageToSend);
        // Object payload = buildGeminiPayload(base64Image, mimeType,
        // LOCATION_ESTIMATION_PROMPT);
        // return geminiApiClient.sendImageToGemini(payload);
        // });

        // tempAnalysisRaw = future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

        // // 3. 解析・推定結果の整形と危険度判定（設計書 6.1〜6.3, 6.6, 6.7）
        // return buildDiagnosisResult(tempAnalysisRaw);

        // } catch (TimeoutException e) {
        // log.error("診断処理がタイムアウト（{}秒）しました。", TIMEOUT_SECONDS);
        // throw new IllegalStateException("診断処理がタイムアウトしました。もう一度お試しください。", e); // 設計書
        // 7.3.2[cite: 8]
        // } catch (InterruptedException e) {
        // Thread.currentThread().interrupt();
        // log.error("診断処理が中断されました。", e);
        // throw new IllegalStateException("画像の解析に失敗しました。", e);
        // } catch (ExecutionException e) {
        // log.error("外部API連携または画像解析中にエラーが発生しました。", e.getCause());
        // throw new IllegalStateException("画像の解析に失敗しました。", e.getCause()); // 設計書
        // 7.3.2[cite: 8]
        // } finally {
        // // 4. 正常終了・異常終了・タイムアウトに関わらず一時データを削除[cite: 8]
        // tempImageBuffer = null;
        // tempAnalysisRaw = null;
        // log.info("画像診断処理を終了し、一時データを破棄しました。");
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

        String format = mime_type.substring(mime_type.indexOf("/") + 1);

        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(image_bytes));
            ByteArrayOutputStream byte_output = new ByteArrayOutputStream();
            ImageIO.write(image, format, byte_output);

            byte[] cleanedBytes = byte_output.toByteArray();
            return cleanedBytes;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private DiagnosisResult response_create(
            byte[] image_bytes,
            String mime_type,
            String prediction_result,
            String evidence_result,
            String verification_result) {

        // API④ 最終結果の整形
        String formattingPrompt = """
                以下の分析結果を統合し、
                撮影場所の推定結果をJSON形式で出力してください。

                【ルール】
                ・API③の整合性確認結果を優先する。
                ・API①が推定困難でも、
                  API③で推定に成功した場合はその結果を採用する。
                ・市区町村まで推定できない場合、
                  locationは「推定困難」とする。
                ・都道府県まで推定できた場合は、
                  prefectureEstimatedをtrueとする。
                ・市区町村まで推定できた場合は、
                  municipalityEstimatedをtrueとする。
                ・根拠のない情報を追加しない。
                ・点数計算および危険度判定は行わない。
                ・JSON以外の文章は出力しない。
                ・Markdownのコードブロックは使用しない。

                【出力形式】
                {
                    "location": "推定撮影場所",
                    "prefectureEstimated": true,
                    "municipalityEstimated": true
                }

                【API① 撮影場所推定結果】
                %s

                【API② 位置特定要因抽出結果】
                %s

                【API③ 整合性確認結果】
                %s

                """.formatted(
                prediction_result,
                evidence_result,
                verification_result);

        // API④の実行
        String final_report = geminiApiClient.generate_text(formattingPrompt);

        System.out.println("【API④ 最終JSON出力結果】");
        System.out.println(final_report);

        ObjectMapper mapper = new ObjectMapper();

        try {
            // 1. API④のJSONを読み込む
            JsonNode locationJson = mapper.readTree(final_report);

            String location = locationJson.path("location").asText("推定困難");

            // 地域推定結果の取得
            if (!locationJson.path("prefectureEstimated").isBoolean()
                    || !locationJson.path("municipalityEstimated").isBoolean()) {
                throw new IllegalArgumentException(
                        "地域推定結果の形式が不正です");
            }

            boolean prefectureEstimated = locationJson.path("prefectureEstimated").asBoolean();

            boolean municipalityEstimated = locationJson.path("municipalityEstimated").asBoolean();

            // 2. API②のJSONを読み込む
            JsonNode evidenceJson = mapper.readTree(evidence_result);

            JsonNode riskFactorsJson = evidenceJson.path("riskFactors");

            if (!riskFactorsJson.isArray()) {
                throw new IllegalArgumentException(
                        "位置特定要因の形式が不正です");
            }

            // 3. JSONをRiskFactorのリストに変換
            List<RiskFactor> riskFactors = mapper.convertValue(
                    riskFactorsJson,
                    new TypeReference<List<RiskFactor>>() {
                    });

            // 4. 点数計算・危険度判定
            RiskScoringService.ScoringOutcome outcome = riskScoringService.calculate(
                    riskFactors,
                    prefectureEstimated,
                    municipalityEstimated);

            // 5. 画像をBase64形式に変換
            String base64_image = Base64.getEncoder().encodeToString(image_bytes);

            String image = "data:" + mime_type + ";base64," + base64_image;

            // 6. 最終診断結果の作成
            DiagnosisResult result = new DiagnosisResult();

            result.setImage(image);
            result.setLocation(location);
            result.setTotalScore(outcome.totalScore());
            result.setRank(outcome.riskLevel());
            result.setRisk(
                    outcome.factors().toArray(new String[0]));

            // デバッグ用
            System.out.println("【点数計算結果】");
            System.out.println("合計点数：" + outcome.totalScore());
            System.out.println("危険度：" + outcome.riskLevel());
            System.out.println("判定理由：" + outcome.reason());

            return result;

        } catch (Exception e) {
            throw new RuntimeException(
                    "診断結果の生成に失敗しました", e);
        }
    }

    private void diagnosis_seve(String job_id, DiagnosisResult result) {
        diagnosis_result.put(job_id, result);
    }

    public String getStatus(String job_id) {
        JobStatus status = diagnosis_status.getIfPresent(job_id);
        if (status == null) {
            return "NOT_FOUND";
        }
        return status.name();
    }

    public DiagnosisResult getResult(String job_id) {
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
                                                        "data", base64Data))))));
    }

    // private DiagnosisResult buildDiagnosisResult(String rawResponse) {
    // // TODO: Geminiレスポンスから「判定結果・推定場所・推定根拠・検出要因」を抽出するパーサーと連携[cite: 8]
    // List<String> detectedFactors = List.of();
    // boolean prefectureEstimated = false;
    // boolean municipalityEstimated = false;

    // RiskScoringService.ScoringOutcome outcome = riskScoringService.calculate(
    // detectedFactors, prefectureEstimated, municipalityEstimated
    // );

    // DiagnosisResult result = new DiagnosisResult();
    // result.setEstimationStatus(municipalityEstimated ? "判定可能" : "推定困難"); // 設計書
    // 6.2[cite: 8]
    // result.setEstimatedLocation(municipalityEstimated ? "推定された市区町村" : "推定困難");
    // result.setEstimationBasis(rawResponse != null ? rawResponse : "根拠不足のため推定困難");
    // result.setDetectedFactors(outcome.factors());
    // result.setTotalScore(outcome.totalScore());
    // result.setRiskLevel(outcome.riskLevel());
    // result.setJudgmentReason(outcome.reason());
    // return result;
    // }
}
