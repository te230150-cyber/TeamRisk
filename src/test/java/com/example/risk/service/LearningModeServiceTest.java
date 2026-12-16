package com.example.risk.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.example.risk.model.learning.LearningSessionData;
import com.example.risk.model.learning.TestQuestion;
import com.example.risk.model.learning.LearningImage;
import com.fasterxml.jackson.databind.ObjectMapper;

public class LearningModeServiceTest {

    private LearningModeService service;
    private MockHttpSession session;

    // 各テストの実行前に初期化
    @BeforeEach
    void setUp(){
        service = new LearningModeService(new ObjectMapper());
        session = new MockHttpSession();
    }

    // Sessionの新規作成
    @Test
    void Session初期化_正常系1(){
        LearningSessionData data = service.startOrResetSession(session);

        assertNotNull(data);
        assertSame(data, session.getAttribute(
            LearningModeService.SESSION_KEY_LEARNING));
    }

    // 既存Sessionデータの初期化
    @Test
    void Session初期化_正常系2(){
        LearningSessionData oldData = service.startOrResetSession(session);
        LearningSessionData newData = service.startOrResetSession(session);

        assertNotSame(oldData, newData);
        assertSame(newData, session.getAttribute(
            LearningModeService.SESSION_KEY_LEARNING));
    }

    // Sessionのデータ取得
    @Test
    void Session取得_正常系1(){
        LearningSessionData data = service.startOrResetSession(session);
        LearningSessionData result = service.getSessionData(session);

        assertSame(data, result);
    }

    // Sessionデータが存在しない
    @Test
    void Session取得_異常系1(){
        assertThrows(IllegalStateException.class, () -> {
            service.getSessionData(session);
        });
    }

    // Sessionデータの型が不正
    @Test
    void Session取得_異常系2(){
        session.setAttribute(
            LearningModeService.SESSION_KEY_LEARNING,
            "不正なデータ");

        assertThrows(IllegalStateException.class, () -> {
            service.getSessionData(session);
        });
    }

    // 利用前テストの問題取得
    @Test
    void 利用前問題取得_正常系(){
        List<TestQuestion> questions = service.getPreQuestions();

        assertNotNull(questions);
        assertEquals(5, questions.size());
    }

    // 利用後テストの問題取得
    @Test
    void 利用後問題取得_正常系(){
        List<TestQuestion> questions = service.getPostQuestions();

        assertNotNull(questions);
        assertEquals(5, questions.size());
    }

    // Sessionデータ削除
    @Test
    void Session削除_正常系1(){
        service.startOrResetSession(session);
        service.clearSessionData(session);

        assertNull(session.getAttribute(
            LearningModeService.SESSION_KEY_LEARNING));
    }

    // Sessionデータが存在しない状態で削除
    @Test
    void Session削除_正常系2(){
        assertDoesNotThrow(() -> {
            service.clearSessionData(session);
        });
    }

    // 診断画像一覧の取得
    @Test
    void 診断画像一覧取得_正常系(){
        List<LearningImage> images = service.getLearningImages();

        assertNotNull(images);
        assertEquals(3, images.size());
    }
}