package com.example.risk.model.learning;

public class LearningImage {

    // 画像ID
    private String id;

    // 画像URL
    private String url;

    // コンストラクタ
    public LearningImage(String id, String url) {
        this.id = id;
        this.url = url;
    }

    public String getId() {
        return id;
    }

    public String getUrl() {
        return url;
    }
}