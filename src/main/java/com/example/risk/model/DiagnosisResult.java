package com.example.risk.model;

import lombok.Data;

@Data
public class DiagnosisResult {

    private String image;       // 診断対象画像
    private String location;    // 推定撮影場所
    private String rank;        // 危険度ランク
    private String[] risk;      // 検出された位置特定要因
    private Integer totalScore; // リスク合計点

}
    