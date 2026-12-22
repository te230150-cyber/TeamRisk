package com.example.risk;

import com.example.risk.model.RiskFactor;
import com.example.risk.service.RiskScoringService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskScoringServiceTest {

    private RiskScoringService riskScoringService;

    @BeforeEach
    void setUp() {
        riskScoringService = new RiskScoringService();
    }

    // テスト用の位置特定要因を生成
    private RiskFactor createFactor(
            String category, String description) {

        RiskFactor factor = new RiskFactor();
        factor.setCategory(category);
        factor.setDescription(description);

        return factor;
    }

    @Test
    @DisplayName("要因なし・地域推定なしの場合は0点でC判定")
    void calculate_noFactors_cLevel() {

        RiskScoringService.ScoringOutcome outcome =
                riskScoringService.calculate(
                        List.of(), false, false);

        assertEquals(0, outcome.totalScore());
        assertEquals("C", outcome.riskLevel());
        assertTrue(outcome.factors().isEmpty());
    }

    @Test
    @DisplayName("重複要因を除外し、地域推定と要因配点を加算する")
    void calculate_deduplicationAndBLevel() {

        // 駅名3点 + 都道府県推定1点 = 4点
        RiskScoringService.ScoringOutcome outcome =
                riskScoringService.calculate(
                        List.of(
                                createFactor("PLACE_NAME", "〇〇駅"),
                                createFactor("PLACE_NAME", " 〇〇駅 "),
                                createFactor("OTHER", "")
                        ),
                        true,
                        false
                );

        assertEquals(4, outcome.totalScore());
        assertEquals("B", outcome.riskLevel());
        assertEquals(2, outcome.factors().size());

        assertTrue(outcome.factors().contains("〇〇駅"));

        assertTrue(outcome.factors().contains(
                "都道府県まで推定可能（1点）"));
    }

    @Test
    @DisplayName("市区町村推定と高配点要因によってA判定となる")
    void calculate_municipalityAndHighScore_aLevel() {

        // 市区町村2点 + 学校4点 + 標識1点 = 7点
        RiskScoringService.ScoringOutcome outcome =
                riskScoringService.calculate(
                        List.of(
                                createFactor("SCHOOL", "〇〇学校"),
                                createFactor("OTHER", "道路標識")
                        ),
                        true,
                        true
                );

        assertEquals(7, outcome.totalScore());
        assertEquals("A", outcome.riskLevel());

        // 店舗2点を追加すると9点
        RiskScoringService.ScoringOutcome additionalOutcome =
                riskScoringService.calculate(
                        List.of(
                                createFactor("SCHOOL", "〇〇学校"),
                                createFactor("FACILITY", "△△店舗"),
                                createFactor("OTHER", "道路標識")
                        ),
                        true,
                        true
                );

        assertEquals(9, additionalOutcome.totalScore());
        assertEquals("A", additionalOutcome.riskLevel());
    }

    @Test
    @DisplayName("合計3点の場合はC判定")
    void calculate_boundary3_cLevel() {

        RiskScoringService.ScoringOutcome outcome =
                riskScoringService.calculate(
                        List.of(
                                createFactor("PLACE_NAME", "〇〇駅")
                        ),
                        false,
                        false
                );

        assertEquals(3, outcome.totalScore());
        assertEquals("C", outcome.riskLevel());
    }

    @Test
    @DisplayName("合計4点の場合はB判定")
    void calculate_boundary4_bLevel() {

        RiskScoringService.ScoringOutcome outcome =
                riskScoringService.calculate(
                        List.of(
                                createFactor("SCHOOL", "〇〇学校")
                        ),
                        false,
                        false
                );

        assertEquals(4, outcome.totalScore());
        assertEquals("B", outcome.riskLevel());
    }

    @Test
    @DisplayName("合計5点の場合はA判定")
    void calculate_boundary5_aLevel() {

        RiskScoringService.ScoringOutcome outcome =
                riskScoringService.calculate(
                        List.of(
                                createFactor("SCHOOL", "〇〇学校"),
                                createFactor("OTHER", "道路標識")
                        ),
                        false,
                        false
                );

        assertEquals(5, outcome.totalScore());
        assertEquals("A", outcome.riskLevel());
    }

    @Test
    @DisplayName("同一要因が複数分類に該当する場合は最高配点を採用する")
    void calculate_duplicateHighestScore() {

        RiskScoringService.ScoringOutcome outcome =
                riskScoringService.calculate(
                        List.of(
                                createFactor("FACILITY", "〇〇学校"),
                                createFactor("SCHOOL", "〇〇学校")
                        ),
                        false,
                        false
                );

        assertEquals(4, outcome.totalScore());
        assertEquals("B", outcome.riskLevel());
        assertEquals(1, outcome.factors().size());
    }

    @Test
    @DisplayName("都道府県と市区町村の推定点数を重複加算しない")
    void calculate_regionDeduplication() {

        RiskScoringService.ScoringOutcome outcome =
                riskScoringService.calculate(
                        List.of(),
                        true,
                        true
                );

        assertEquals(2, outcome.totalScore());
        assertEquals("C", outcome.riskLevel());
        assertEquals(1, outcome.factors().size());

        assertTrue(outcome.factors().contains(
                "市区町村まで推定可能（2点）"));
    }
}