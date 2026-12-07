package com.example.risk.controller;

import com.example.risk.service.LearningModeService;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.http.HttpSession;

import java.util.List;

import org.springframework.ui.Model;

import com.example.risk.model.learning.LearningSessionData;
import com.example.risk.model.learning.TestQuestion;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.example.risk.model.learning.TestAnswer;
import com.example.risk.model.learning.TestResult;

@Controller
@RequestMapping("/quiz")
public class QuizController {

    private final LearningModeService learningModeService;

    QuizController(LearningModeService learningModeService) {
        this.learningModeService = learningModeService;
    }

    @GetMapping("top")
    public String showTop() {
        return "quiz/top";
    }

    @PostMapping("/start")
    public String postMethodName(HttpSession session) {
        learningModeService.startOrResetSession(session);
        return "redirect:/quiz/pre?number=1";
    }

    // 利用前テスト画面の表示
    // 利用前テスト画面の表示
    @GetMapping("/pre")
    public String showPreTest(
            @RequestParam(value = "number", required = false) Integer number,
            Model model,
            HttpSession session) {

        // Sessionから学習データを取得
        LearningSessionData data = learningModeService.getSessionData(session);

        // 利用前テストの問題一覧を取得
        List<TestQuestion> questions = learningModeService.getPreQuestions();

        // 表示する問題番号を取得
        int questionNumber = number != null
                ? number
                : data.getCurrentQuestionNumber();

        // 問題番号の妥当性を確認
        if (questionNumber < 1
                || questionNumber > questions.size()
                || questionNumber > data.getCurrentQuestionNumber()) {

            return "redirect:/quiz/pre?number="
                    + data.getCurrentQuestionNumber();
        }

        // 表示する問題データを取得
        TestQuestion question = learningModeService.getQuestion(questions, questionNumber);

        // 保存済みの解答を取得
        Integer selectedAnswer = data.getPreTestResult()
                .getAnswers()
                .stream()
                .filter(a -> a.getQuestionId() == question.getQuestionId())
                .map(TestAnswer::getSelectedAnswer)
                .findFirst()
                .orElse(null);

        // 画面に必要なデータを渡す
        model.addAttribute("testType", "pre");
        model.addAttribute("questionNumber", questionNumber);
        model.addAttribute("questionId", question.getQuestionId());
        model.addAttribute("questionText", question.getQuestion());
        model.addAttribute("imageUrl", question.getImagePath());
        model.addAttribute("choices", question.getChoices());
        model.addAttribute("selectedAnswer", selectedAnswer);

        return "quiz/test";
    }

    // 利用前テストの解答処理
    @PostMapping("/pre/answer")
    public String answerPreTest(
            @RequestParam("questionId") int questionId,
            @RequestParam("answer") int answer,
            HttpSession session) {

        // Sessionから学習データを取得
        LearningSessionData data = learningModeService.getSessionData(session);

        // 利用前テストの問題一覧を取得
        List<TestQuestion> questions = learningModeService.getPreQuestions();

        // 利用前テストの結果データを取得
        TestResult result = data.getPreTestResult();

        // 全問解答済みの場合は完了画面へ遷移
        if (result.getAnswers().size() >= questions.size()) {
            return "redirect:/quiz/pre/complete";
        }
        int questionNumber = 0;
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).getQuestionId() == questionId) {
                questionNumber = i + 1;
                break;
            }
        }

        if (questionNumber == 0 || questionNumber > data.getCurrentQuestionNumber()) {
            return "redirect:/quiz/pre?number=" + data.getCurrentQuestionNumber();
        }

        // 現在の問題を取得
        TestQuestion question = learningModeService.getQuestion(questions, questionNumber);

        // 選択肢番号の妥当性を確認
        if (answer < 1 || answer > question.getChoices().size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "不正な解答です");
        }

        // 解答済みのデータを検索
        TestAnswer existingAnswer = result.getAnswers()
                .stream()
                .filter(a -> a.getQuestionId() == questionId)
                .findFirst()
                .orElse(null);

        if (existingAnswer != null) {

            // 解答済みの場合は既存の解答を更新
            existingAnswer.setSelectedAnswer(answer);

        } else {

            // 未解答の場合は新しく解答データを作成
            TestAnswer testAnswer = new TestAnswer();
            testAnswer.setQuestionId(questionId);
            testAnswer.setSelectedAnswer(answer);

            // Session内の解答一覧に追加
            result.getAnswers().add(testAnswer);
        }

        // 全問解答した場合
        if (result.getAnswers().size() == questions.size()) {

            // Serviceで採点を実施
            TestResult gradedResult = learningModeService.gradeTest(
                    questions, result.getAnswers());

            // 採点結果をSessionに保存
            data.setPreTestResult(gradedResult);

            // 利用前テスト完了画面へ遷移
            return "redirect:/quiz/pre/complete";
        }

        // 問題番号を1つ進める
        if(questionNumber==data.getCurrentQuestionNumber()){
        data.setCurrentQuestionNumber(questionNumber + 1);
        }

        // 次の問題を表示
        return "redirect:/quiz/pre?number=" + (questionNumber + 1);
    }

    // 利用前テスト完了画面
    @GetMapping("/pre/complete")
    public String showPreComplete(HttpSession session) {

        LearningSessionData data = learningModeService.getSessionData(session);

        // 利用前テストが終了しているか確認
        if (data.getPreTestResult().getAnswers().size() < learningModeService.getPreQuestions().size()) {

            return "redirect:/quiz/pre";
        }

        return "quiz/pre-complete";
    }

    @GetMapping("/select")
    public String showSelect(Model model, HttpSession session) {
        // Sessionから学習データを取得
        LearningSessionData data = learningModeService.getSessionData(session);
        // 利用前テストが終了してるかの確認
        if (data.getPreTestResult().getAnswers().size() < learningModeService.getPreQuestions().size()) {
            return "redirect:/quiz/pre";

        }

        model.addAttribute("images", learningModeService.getLearningImages());

        return "quiz/select";
    }

    // 学習モードの診断開始処理
    @PostMapping("/diagnosis/start")
    public String startDiagnosis(
            @RequestParam("selectedImageId") String selectedImageId,
            HttpSession session) {

        // Sessionから学習データを取得
        LearningSessionData data = learningModeService.getSessionData(session);

        // 利用前テストが終了しているか確認
        if (data.getPreTestResult().getAnswers().size() < learningModeService.getPreQuestions().size()) {

            return "redirect:/quiz/pre";
        }

        // 選択された画像IDの妥当性を確認
        boolean valid = learningModeService.getLearningImages()
                .stream()
                .anyMatch(image -> image.getId().equals(selectedImageId));

        if (!valid) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "不正な画像IDです");
        }

        // 選択された画像IDをSessionに保存
        data.setSelectedImageId(selectedImageId);

        // 動作確認用
        System.out.println("選択画像ID：" + data.getSelectedImageId());

        // 一時的に画像選択画面へ戻る
        return "redirect:/quiz/select";
    }

}
