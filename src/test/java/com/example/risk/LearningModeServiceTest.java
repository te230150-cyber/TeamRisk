package com.example.risk;

import com.example.risk.service.LearningModeService;
import static org.junit.jupiter.api.Assertions.*;

import com.example.risk.model.learning.LearningSessionData;
import com.example.risk.model.learning.TestQuestion;
import com.example.risk.model.learning.TestAnswer;
import com.example.risk.model.learning.TestResult;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.util.ArrayList;
import java.util.List;


class LearningModeServiceTest {

    private LearningModeService service;
    private MockHttpSession session;

    /**
     * 各テストの実行前に初期化する
     */
    @BeforeEach
    void setUp() {
        service = new LearningModeService(new ObjectMapper());
        session = new MockHttpSession();
    }

    /**
     * No.1 利用前テストのJSON読み込み
     */
    @Test
    void testGetPreQuestions() {

        List<TestQuestion> questions = service.getPreQuestions();

        assertEquals(5, questions.size());
    }

    /**
     * No.2 利用後テストのJSON読み込み
     */
    @Test
    void testGetPostQuestions() {

        List<TestQuestion> questions = service.getPostQuestions();

        assertEquals(5, questions.size());
    }

    /**
     * No.3 指定した問題の取得
     */
    @Test
    void testGetQuestion() {

        TestQuestion question =
                service.getQuestion(service.getPreQuestions(), 1);

        assertEquals(1, question.getQuestionId());
        assertEquals(2, question.getCorrectAnswer());
        assertEquals(4, question.getChoices().size());
    }

    /**
     * No.4 全問正解
     */
    @Test
    void testGradeAllCorrect() {

        List<TestAnswer> answers = createAnswers(2, 3, 1, 4, 2);

        TestResult result =
                service.gradeTest(service.getPreQuestions(), answers);

        assertEquals(10, result.getScore());
        assertEquals(5, result.getCorrectCount());

        // 利用後テストでも全問正解を確認
        TestResult postResult = service.gradeTest(
                service.getPostQuestions(),
                createAnswers(3, 1, 4, 2, 1)
        );

        assertEquals(10, postResult.getScore());
        assertEquals(5, postResult.getCorrectCount());
    }

    /**
     * No.5 3問正解
     */
    @Test
    void testGradePartialCorrect() {

        List<TestAnswer> answers = createAnswers(2, 3, 1, 1, 1);

        TestResult result =
                service.gradeTest(service.getPreQuestions(), answers);

        assertEquals(6, result.getScore());
        assertEquals(3, result.getCorrectCount());
    }

    /**
     * No.6 全問不正解
     */
    @Test
    void testGradeAllIncorrect() {

        List<TestAnswer> answers = createAnswers(1, 1, 2, 1, 1);

        TestResult result =
                service.gradeTest(service.getPreQuestions(), answers);

        assertEquals(0, result.getScore());
        assertEquals(0, result.getCorrectCount());
    }

    /**
     * No.7 解答の重複
     */
    @Test
    void testDuplicateAnswer() {

        List<TestAnswer> answers = createAnswers(2, 3, 1, 4, 2);

        // 第2問の問題IDを1に変更し、重複させる
        answers.get(1).setQuestionId(1);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.gradeTest(
                        service.getPreQuestions(), answers)
        );
    }

    /**
     * No.8 不正な選択肢番号
     */
    @Test
    void testInvalidAnswer() {

        // 選択肢は1～4だが、5を指定する
        List<TestAnswer> answers = createAnswers(5, 3, 1, 4, 2);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.gradeTest(
                        service.getPreQuestions(), answers)
        );
    }

    /**
     * No.9 Sessionの初期化
     */
    @Test
    void testStartOrResetSession() {

        LearningSessionData data =
                service.startOrResetSession(session);

        assertNotNull(data);
        assertEquals(1, data.getCurrentQuestionNumber());
        assertEquals(0, data.getPreTestResult().getScore());
        assertEquals(0, data.getPostTestResult().getScore());

        assertSame(data, session.getAttribute(
                LearningModeService.SESSION_KEY_LEARNING));
    }

    /**
     * No.10 Sessionの取得
     */
    @Test
    void testGetSessionData() {

        LearningSessionData expected =
                service.startOrResetSession(session);

        LearningSessionData actual =
                service.getSessionData(session);

        assertSame(expected, actual);
    }

    /**
     * No.11 Sessionの削除
     */
    @Test
    void testClearSessionData() {

        service.startOrResetSession(session);

        service.clearSessionData(session);

        assertNull(session.getAttribute(
                LearningModeService.SESSION_KEY_LEARNING));
    }

    /**
     * No.12 利用前後の得点差
     */
    @Test
    void testCalculateScoreDifference() {

        LearningSessionData data =
                service.startOrResetSession(session);

        data.getPreTestResult().setScore(4);
        data.getPostTestResult().setScore(8);

        assertEquals(4, service.calculateScoreDifference(data));
    }

    /**
     * テスト用の解答一覧を生成する共通メソッド
     */
    private List<TestAnswer> createAnswers(int... selectedAnswers) {

        List<TestAnswer> answers = new ArrayList<>();

        for (int i = 0; i < selectedAnswers.length; i++) {

            TestAnswer answer = new TestAnswer();

            answer.setQuestionId(i + 1);
            answer.setSelectedAnswer(selectedAnswers[i]);

            answers.add(answer);
        }

        return answers;
    }
}
