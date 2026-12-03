package com.example.risk.model.learning;

/**
 * 学習・評価モードの進行状況を管理するクラス。
 * HTTP Sessionに保存し、画面間でデータを共有する。
 */
public class LearningSessionData {

    // 利用前テストの結果
    private TestResult preTestResult = new TestResult();

    // 利用後テストの結果
    private TestResult postTestResult = new TestResult();

    // 現在の出題番号（1～5）
    private int currentQuestionNumber = 1;

    // 選択された学習用画像のID
    private Integer selectedImageId;

    public LearningSessionData() {
    }

    public TestResult getPreTestResult() {
        return preTestResult;
    }

    public void setPreTestResult(TestResult preTestResult) {
        this.preTestResult = preTestResult;
    }

    public TestResult getPostTestResult() {
        return postTestResult;
    }

    public void setPostTestResult(TestResult postTestResult) {
        this.postTestResult = postTestResult;
    }

    public int getCurrentQuestionNumber() {
        return currentQuestionNumber;
    }

    public void setCurrentQuestionNumber(int currentQuestionNumber) {
        this.currentQuestionNumber = currentQuestionNumber;
    }

    public Integer getSelectedImageId() {
        return selectedImageId;
    }

    public void setSelectedImageId(Integer selectedImageId) {
        this.selectedImageId = selectedImageId;
    }
}