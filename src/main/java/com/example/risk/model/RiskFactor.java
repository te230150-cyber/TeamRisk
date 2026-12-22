package com.example.risk.model;

import lombok.Data;

@Data
public class RiskFactor {

    private String category;    // 位置特定要因の分類コード
    private String description; // 検出された要因の内容

}