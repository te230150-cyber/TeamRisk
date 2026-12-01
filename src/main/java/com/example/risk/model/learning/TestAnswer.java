package com.example.risk.model.learning;

/**
 * 利用者が回答した内容を管理するクラス。
 * テストの回答受付および採点処理に使用する。
 */
public class TestAnswer {

    // 回答対象の問題ID
    private int questionId;

    // 利用者が選択した選択肢番号
    private Integer selectedAnswer;

    public TestAnswer() {
    }

    public int getQuestionId() {
        return questionId;
    }

    public void setQuestionId(int questionId) {
        this.questionId = questionId;
    }

    public Integer getSelectedAnswer() {
        return selectedAnswer;
    }

    public void setSelectedAnswer(Integer selectedAnswer) {
        this.selectedAnswer = selectedAnswer;
    }
}