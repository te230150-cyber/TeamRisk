package com.example.risk.service;

import com.example.risk.model.RiskFactor;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.example.risk.model.RiskFactor;

@Service
public class RiskScoringService {

    private RiskFactor createFactor(String category,String description){
        RiskFactor factor = new RiskFactor();

        factor.setCategory(category);
        factor.setDescription(description);

        return factor;
    }

    // 点数計算結果
    public record ScoringOutcome(
            int totalScore,
            String riskLevel,
            List<String> factors,
            String reason
    ) {}

    public ScoringOutcome calculate(
            List<RiskFactor> rawDetectedFactors,
            boolean prefectureEstimated,
            boolean municipalityEstimated
    ) {

        // 検出要因と点数を保持
        Map<String, Integer> uniqueFactors =
                new LinkedHashMap<>();

        // 1. 検出要因の分類・重複排除
        if (rawDetectedFactors != null) {

            for (RiskFactor factor : rawDetectedFactors) {

                if (factor == null
                        || factor.getCategory() == null
                        || factor.getDescription() == null
                        || factor.getDescription().isBlank()) {
                    continue;
                }

                String description =
                        factor.getDescription().trim();

                int factorScore =
                        resolveFactorScore(factor.getCategory());

                // 同一要因は最高配点のみ採用
                uniqueFactors.merge(
                        description,
                        factorScore,
                        Math::max);
            }
        }

        // 2. 検出要因の合計点数
        int score = uniqueFactors.values()
                .stream()
                .mapToInt(Integer::intValue)
                .sum();

        // 画面表示用の検出要因
        List<String> factors =
                new ArrayList<>(uniqueFactors.keySet());

        // 3. 地域推定レベルによる加点
        if (municipalityEstimated) {

            score += 2;
            factors.add("市区町村まで推定可能（2点）");

        } else if (prefectureEstimated) {

            score += 1;
            factors.add("都道府県まで推定可能（1点）");
        }

        // 4. 危険度判定
        String riskLevel;

        if (score >= 5) {
            riskLevel = "A";
        } else if (score == 4) {
            riskLevel = "B";
        } else {
            riskLevel = "C";
        }

        // 5. 判定理由
        String reason = String.format(
                "合計リスク点数は%d点となり、"
                + "判定基準に基づき%sランクと判定しました。",
                score,
                riskLevel
        );

        return new ScoringOutcome(
                score,
                riskLevel,
                List.copyOf(factors),
                reason
        );
    }

    // 分類コードごとの配点
    private int resolveFactorScore(String category) {

        return switch (category) {
            case "PREFECTURE" -> 1;
            case "MUNICIPALITY" -> 2;
            case "PLACE_NAME" -> 3;
            case "FACILITY" -> 2;
            case "SCHOOL" -> 4;
            case "ADDRESS" -> 4;
            case "BUILDING" -> 1;
            case "LANDSCAPE" -> 1;
            case "MONUMENT" -> 2;
            case "OTHER" -> 1;

            default -> throw new IllegalArgumentException(
                    "未定義の分類コード: " + category);
        };
    }
}