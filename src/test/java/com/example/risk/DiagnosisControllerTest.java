package com.example.risk;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.example.risk.controller.DiagnosisController;
import com.example.risk.controller.MainController;



@WebMvcTest(DiagnosisController.class)
public class DiagnosisControllerTest {
    @Autowired
    private MockMvc mockmvc;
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
}
