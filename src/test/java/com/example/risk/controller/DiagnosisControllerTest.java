package com.example.risk.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import com.example.risk.model.DiagnosisSession;
import com.example.risk.service.DiagnosisService;

@WebMvcTest(DiagnosisController.class)
public class DiagnosisControllerTest {

    @Autowired
    private MockMvc mockmvc;

    @MockBean
    private DiagnosisService diagnosis_service;


    // アップロード画面表示
    @Test
    void アップロード画面表示_正常系() throws Exception {

        mockmvc.perform(get("/diagnosis/top"))
            .andExpect(status().isOk())
            .andExpect(view().name("diagnosis/upload"))
            .andExpect(model().attributeExists("diagnosisform"));
    }


    // JPEG画像のアップロード
    @Test
    void アップロード処理_正常系1() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.jpg",
            "image/jpeg",
            "dummy image".getBytes()
        );

        mockmvc.perform(multipart("/diagnosis/upload").file(file))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(true))
            .andExpect(request().sessionAttribute(
                "DiagnosisSession", anyDiagnosisSession()));
    }


    // PNG画像のアップロード
    @Test
    void アップロード処理_正常系2() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.png",
            "image/png",
            "dummy image".getBytes()
        );

        mockmvc.perform(multipart("/diagnosis/upload").file(file))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(true));
    }


    // 非対応形式のファイル
    @Test
    void アップロード処理_異常系1() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.svg",
            "image/svg+xml",
            "dummy image".getBytes()
        );

        mockmvc.perform(multipart("/diagnosis/upload").file(file))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(false));
    }


    // 空ファイル
    @Test
    void アップロード処理_異常系2() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.jpg",
            "image/jpeg",
            new byte[0]
        );

        mockmvc.perform(multipart("/diagnosis/upload").file(file))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(false));
    }


    // ファイル未指定
    @Test
    void アップロード処理_異常系3() throws Exception {

        mockmvc.perform(multipart("/diagnosis/upload"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(false));
    }


    // 診断処理開始成功
    @Test
    void 診断処理開始_正常系() throws Exception {

        when(diagnosis_service.execute(
            anyString(), any(MultipartFile.class)))
            .thenReturn(true);

        DiagnosisSession dummy = new DiagnosisSession();

        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.jpg",
            "image/jpeg",
            "dummy image".getBytes()
        );

        dummy.setImage(file);

        mockmvc.perform(post("/diagnosis/start")
                .sessionAttr("DiagnosisSession", dummy))
            .andExpect(status().isFound())
            .andExpect(result -> {

                // JobIDがSessionデータに保存されているか
                assertNotNull(dummy.getJobId());

                // リダイレクト先が正しいか
                assertEquals(
                    "/diagnosis/progress/" + dummy.getJobId(),
                    result.getResponse().getRedirectedUrl()
                );
            });

        // Serviceが正しい引数で呼び出されたか
        verify(diagnosis_service).execute(
            dummy.getJobId(), file);
    }


    // 診断処理開始失敗
    @Test
    void 診断処理開始_異常系() throws Exception {

        when(diagnosis_service.execute(
            anyString(), any(MultipartFile.class)))
            .thenReturn(false);

        DiagnosisSession dummy = new DiagnosisSession();

        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.jpg",
            "image/jpeg",
            "dummy image".getBytes()
        );

        dummy.setImage(file);

        mockmvc.perform(post("/diagnosis/start")
                .sessionAttr("DiagnosisSession", dummy))
            .andExpect(status().isOk())
            .andExpect(view().name("diagnosis/upload"))
            .andExpect(model().attribute(
                "message", "エラーが発生しました。"));
    }


    // JobIDが一致する場合
    @Test
    void 診断処理中_正常系() throws Exception {

        DiagnosisSession diagnosis_session =
            new DiagnosisSession();

        diagnosis_session.setJobId("abcdef");

        mockmvc.perform(get("/diagnosis/progress/abcdef")
                .sessionAttr("DiagnosisSession", diagnosis_session))
            .andExpect(status().isOk())
            .andExpect(view().name("/diagnosis/progress"));
    }


    // JobIDが一致しない場合
    @Test
    void 診断処理中_異常系() throws Exception {

        DiagnosisSession diagnosis_session =
            new DiagnosisSession();

        diagnosis_session.setJobId("abcdef");

        mockmvc.perform(get("/diagnosis/progress/xyz")
                .sessionAttr("DiagnosisSession", diagnosis_session))
            .andExpect(status().isNotFound());
    }


    // 診断処理状態確認
    @Test
    void 診断処理状態確認_正常系() throws Exception {

        when(diagnosis_service.getStatus("abcdef"))
            .thenReturn("SUCCESS");

        DiagnosisSession diagnosis_session =
            new DiagnosisSession();

        diagnosis_session.setJobId("abcdef");

        mockmvc.perform(get("/diagnosis/status/abcdef")
                .sessionAttr("DiagnosisSession", diagnosis_session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SUCCESS"));

        verify(diagnosis_service).getStatus("abcdef");
    }


    // JobIDが一致しない場合
    @Test
    void 診断処理状態確認_異常系() throws Exception {

        DiagnosisSession diagnosis_session =
            new DiagnosisSession();

        diagnosis_session.setJobId("abcdef");

        mockmvc.perform(get("/diagnosis/status/xyz")
                .sessionAttr("DiagnosisSession", diagnosis_session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("error"));

        // Serviceが呼び出されていないことを確認
        verifyNoInteractions(diagnosis_service);
    }


    // Session属性の型を確認するMatcher
    private org.hamcrest.Matcher<DiagnosisSession> anyDiagnosisSession() {
        return org.hamcrest.Matchers.instanceOf(DiagnosisSession.class);
    }
}