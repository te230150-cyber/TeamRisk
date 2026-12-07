
package com.example.risk.service;

import com.example.risk.model.learning.LearningSessionData;
import com.example.risk.model.learning.TestQuestion;
import com.example.risk.model.learning.TestAnswer;
import com.example.risk.model.learning.TestResult;
import com.example.risk.model.learning.LearningImage;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;

import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Service;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class LearningModeService {

    // Sessionに保存する際の属性名
    public static final String SESSION_KEY_LEARNING = "LEARNING_SESSION_DATA";

    // 1問あたりの配点
    private static final int POINTS_PER_QUESTION = 2;

    // テストの問題数
    private static final int QUESTION_COUNT = 5;

    // JSONをJavaオブジェクトに変換する
    private final ObjectMapper objectMapper;

    public LearningModeService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 学習モード開始時にSessionデータを初期化する
     */
    public LearningSessionData startOrResetSession(HttpSession session) {

        LearningSessionData data = new LearningSessionData();

        session.setAttribute(SESSION_KEY_LEARNING, data);

        return data;
    }

    /**
     * Sessionに保存されている学習データを取得する
     */
    public LearningSessionData getSessionData(HttpSession session) {

        Object data = session.getAttribute(SESSION_KEY_LEARNING);

        if (data instanceof LearningSessionData learningData) {
            return learningData;
        }

        throw new IllegalStateException("学習データが存在しません");
    }

    /**
     * JSONファイルから問題一覧を読み込む
     */
    private List<TestQuestion> loadQuestions(String path) {

        try (InputStream input = new ClassPathResource(path).getInputStream()) {

            return objectMapper.readValue(
                    input,
                    new TypeReference<List<TestQuestion>>() {
                    });

        } catch (IOException e) {
            throw new IllegalStateException("問題の読み込みに失敗しました", e);
        }
    }

    /**
     * 利用前テストの問題一覧を取得する
     */
    public List<TestQuestion> getPreQuestions() {
        return loadQuestions("data/pre-test.json");
    }

    /**
     * 利用後テストの問題一覧を取得する
     */
    public List<TestQuestion> getPostQuestions() {
        return loadQuestions("data/post-test.json");
    }

    /**
     * 問題IDに対応する問題を取得する
     */
    public TestQuestion getQuestion(
            List<TestQuestion> questions, int questionId) {

        for (TestQuestion question : questions) {

            if (question.getQuestionId() == questionId) {
                return question;
            }
        }

        throw new IllegalArgumentException("問題が存在しません");
    }

    /**
     * 利用者の解答を採点する
     * 利用前・利用後テストで共通して使用する
     */
    public TestResult gradeTest(
            List<TestQuestion> questions,
            List<TestAnswer> userAnswers) {

        // 問題数と解答数を確認
        if (questions == null || userAnswers == null
                || questions.size() != QUESTION_COUNT
                || userAnswers.size() != QUESTION_COUNT) {

            throw new IllegalArgumentException("問題数または解答数が不正です");
        }

        int correctCount = 0;

        // 解答済みの問題IDを管理する
        Set<Integer> answeredIds = new HashSet<>();

        for (TestAnswer answer : userAnswers) {

            // 解答の存在と重複を確認
            if (answer == null
                    || !answeredIds.add(answer.getQuestionId())) {

                throw new IllegalArgumentException("解答が不正または重複しています");
            }

            // 解答に対応する問題を取得
            TestQuestion question = getQuestion(questions, answer.getQuestionId());

            Integer selectedAnswer = answer.getSelectedAnswer();

            // 選択肢番号の確認
            if (selectedAnswer == null
                    || selectedAnswer < 1
                    || selectedAnswer > question.getChoices().size()) {

                throw new IllegalArgumentException("選択肢番号が不正です");
            }

            // 正解番号と利用者の解答番号を比較
            if (question.getCorrectAnswer() == selectedAnswer) {
                correctCount++;
            }
        }

        // 採点結果を生成する
        TestResult result = new TestResult();

        result.setCorrectCount(correctCount);
        result.setScore(correctCount * POINTS_PER_QUESTION);
        result.setAnswers(new ArrayList<>(userAnswers));

        return result;
    }

    /**
     * 利用前・利用後テストの得点差を算出する
     * 両方のテスト終了後に使用する
     */
    public int calculateScoreDifference(LearningSessionData data) {

        return data.getPostTestResult().getScore()
                - data.getPreTestResult().getScore();
    }

    /**
     * 学習モード終了時にSessionデータを削除する
     */
    public void clearSessionData(HttpSession session) {
        session.removeAttribute(SESSION_KEY_LEARNING);
    }

    /**
     * 学習モードで使用する診断画像一覧を取得する
     * 画像の選定は暫定的なものとする
     */
    public List<LearningImage> getLearningImages() {
        return List.of(
                new LearningImage(
                        "PHOTO012",
                        "/image/diagnosis/PHOTO012.jpeg"),
                new LearningImage(
                        "PHOTO013",
                        "/image/diagnosis/PHOTO013.jpeg"),
                new LearningImage(
                        "PHOTO014",
                        "/image/diagnosis/PHOTO014.jpeg"));
    }
}
