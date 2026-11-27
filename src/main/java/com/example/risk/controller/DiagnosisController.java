package com.example.risk.controller;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import com.example.risk.model.DiagnosisForm;
import com.example.risk.model.DiagnosisSession;
import com.example.risk.service.DiagnosisService;

import jakarta.servlet.http.HttpSession;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;




@Controller
@RequestMapping("/diagnosis")
public class DiagnosisController {
    
    private final DiagnosisService diagnosis_service;

    public DiagnosisController(DiagnosisService diagnosis_Service){
        this.diagnosis_service = diagnosis_Service;
    }

    @GetMapping("/top")
    public String diagnosis_top(Model model) {
        model.addAttribute("diagnosisform",new DiagnosisForm());
        return "diagnosis/upload";
    }

    @PostMapping("upload")
    @ResponseBody
    public Map<String,Boolean> postMethodName(HttpSession http, @ModelAttribute DiagnosisForm diagnosis_Form) {

        DiagnosisSession diagnosis_session = new DiagnosisSession();
        diagnosis_session.setImage(diagnosis_Form.getImage());

        http.setAttribute("DiagnosisSession", diagnosis_session);

        MultipartFile file = diagnosis_Form.getImage();

        Map<String,Boolean> response = new HashMap<>();

        if(file == null || file.isEmpty()){
            response.put("status", false);
            return response;
        }

        if(!"image/jpeg".equals(file.getContentType()) && !"image/ping".equals(file.getContentType())){
            response.put("status", false);
            return response;
        }

        response.put("status",true);
        return response;
    }

    @PostMapping("start")
    public String diagnosis_start(HttpSession http) {
        DiagnosisSession diagnosis_session = (DiagnosisSession)http.getAttribute("DiagnosisSession");

        MultipartFile file = diagnosis_session.getImage();
        String jobId = UUID.randomUUID().toString();

        diagnosis_service.execute(jobId,file);

        return "redirect:/diagnosis/progress/"+jobId;
    }
    
}
