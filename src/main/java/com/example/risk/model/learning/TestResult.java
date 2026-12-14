package com.example.risk.model.learning;

import java.util.ArrayList;
import java.util.List;

/**
 * 学習テストの採点結果を管理するクラス。
 * 利用前後のテスト結果の保持および比較に使用する。
 */
public class TestResult {

    // テストの得点（0～10点）
    private int score;

    // 正解した問題数（0～5問）
    private int correctCount;

    // 利用者の回答一覧
    private List<TestAnswer> answers = new ArrayList<>();

    public TestResult() {
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public int getCorrectCount() {
        return correctCount;
    }

    public void setCorrectCount(int correctCount) {
        this.correctCount = correctCount;
    }

    public List<TestAnswer> getAnswers() {
        return answers;
    }

    public void setAnswers(List<TestAnswer> answers) {
        this.answers = answers;
    }
}