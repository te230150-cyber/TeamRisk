package com.example.risk.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.http.HttpSession;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.example.risk.service.LearningModeService;

@WebMvcTest (QuizController.class)
public class QuizControllerTest{
	@Autowired 
	private MockMvc mockMvc;

	@MockBean 
	private LearningModeService learningModeService;

	//学習モードトップ画面表示
	@Test 
	void 学習モードトップ画面表示_正常系() throws Exception{
		mockMvc.perform(get("/quiz/top"))
		.andExpect(status().isOk())
		.andExpect(view().name("quiz/top"));
	}

	//学習開始
	@Test 
	void 学習開始_正常系() throws Exception{
		mockMvc.perform(post("/quiz/start"))
		.andExpect(status().isFound())
		.andExpect(redirectedUrl("/quiz/pre?number=1"));

		verify(learningModeService)
		.startOrResetSession(any(HttpSession.class));

	}
}
