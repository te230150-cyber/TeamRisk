package com.example.risk;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.example.risk.controller.DiagnosisController;
import com.example.risk.controller.MainController;
import com.example.risk.model.DiagnosisSession;
import com.example.risk.service.DiagnosisService;



@WebMvcTest(DiagnosisController.class)
public class DiagnosisControllerTest {

    @Autowired
    MockMvc mockmvc;

    @MockBean  
    DiagnosisService diagnosis_service;


    @Test
    void アップロード画面表示_正常系1() throws Exception{
        mockmvc.perform(get("/diagnosis/top"))
            .andExpect(status().isOk())
            .andExpect(view().name("diagnosis/upload"));
    }

    @Test
    void アップロード処理_正常系() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.jpg",
            "image/jpeg",
            "dummy image".getBytes()
        );
        mockmvc.perform(multipart("/diagnosis/upload").file(file))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value((true)));
    }

    @Test
    void アップロード処理_異常系() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.jpg",
            "image/svg",
            "dummy image".getBytes()
        );
        mockmvc.perform(multipart("/diagnosis/upload").file(file))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value((false)));
    }

    @Test
    void 診断処理開始_正常系() throws Exception {
        when(diagnosis_service.execute(anyString(),any(MultipartFile.class))).thenReturn(true);
        DiagnosisSession dummy = new DiagnosisSession();
        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.jpg",
            "image/jpg",
            "dummy image".getBytes()
        );
        dummy.setImage(file);
        mockmvc.perform(post("/diagnosis/start").sessionAttr("DiagnosisSession", dummy))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/diagnosis/progress/"+dummy.getJobId()));
    }

    @Test
    void 診断処理開始_異常系() throws Exception {
        when(diagnosis_service.execute(anyString(),any(MultipartFile.class))).thenReturn(false);
        DiagnosisSession dummy = new DiagnosisSession();
        MockMultipartFile file = new MockMultipartFile(
            "image",
            "test.jpg",
            "image/jpg",
            "dummy image".getBytes()
        );
        dummy.setImage(file);
        mockmvc.perform(post("/diagnosis/start").sessionAttr("DiagnosisSession", dummy))
        .andExpect(status().isOk())
        .andExpect(model().attribute("message", "エラーが発生しました。"));
    }

    @Test
    void 診断処理中_正常系() throws Exception {
        DiagnosisSession diagnosis_session = new DiagnosisSession();
        diagnosis_session.setJobId("abcdef");
        mockmvc.perform(get("/diagnosis/progress/abcdef").sessionAttr("DiagnosisSession", diagnosis_session))
        .andExpect(status().isOk())
        .andExpect(view().name("/diagnosis/progress"));
    }

    @Test
    void 診断処理状態確認_正常系() throws Exception{
        when(diagnosis_service.getStatus(anyString())).thenReturn("SUCCESS");
        DiagnosisSession diagnosis_session = new DiagnosisSession();
        diagnosis_session.setJobId("abcdef");
        mockmvc.perform(get("/diagnosis/status/abcdef").sessionAttr("DiagnosisSession", diagnosis_session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("SUCCESS"));

    }
}
