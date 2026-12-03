package com.example.risk.model.learning;

import java.util.List;

/**
 * 学習テストで出題する問題を管理するクラス。
 * 利用前テストおよび利用後テストで共通して使用する。
 */
public class TestQuestion {

    // 問題ID
    private int questionId;

    // 問題文
    private String question;

    // 問題画像のパス
    private String imagePath;

    // 選択肢一覧
    private List<String> choices;

    // 正解となる選択肢番号
    private int correctAnswer;

    public TestQuestion() {
    }

    public int getQuestionId() {
        return questionId;
    }

    public void setQuestionId(int questionId) {
        this.questionId = questionId;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public List<String> getChoices() {
        return choices;
    }

    public void setChoices(List<String> choices) {
        this.choices = choices;
    }

    public int getCorrectAnswer() {
        return correctAnswer;
    }

    public void setCorrectAnswer(int correctAnswer) {
        this.correctAnswer = correctAnswer;
    }
}