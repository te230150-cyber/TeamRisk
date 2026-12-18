package com.example.risk.controller;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
// import java.util.concurrent.CompletableFuture;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.example.risk.model.DiagnosisForm;
import com.example.risk.model.DiagnosisResult;
import com.example.risk.model.DiagnosisSession;
import com.example.risk.service.DiagnosisService;

import jakarta.servlet.http.HttpSession;

// import jakarta.servlet.http.HttpSession;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
// import org.springframework.web.bind.annotation.RequestBody;
// import org.springframework.web.bind.annotation.RequestParam;





@Controller
@RequestMapping("/diagnosis")
public class DiagnosisController {
    
    private final DiagnosisService diagnosis_service;

    public DiagnosisController(DiagnosisService diagnosis_service){
        this.diagnosis_service = diagnosis_service;
    }

    @GetMapping("/top")
    public String diagnosis_top(Model model) {
        model.addAttribute("diagnosisform",new DiagnosisForm());
        return "diagnosis/upload";
    }

    @PostMapping("upload")
    @ResponseBody
    public Map<String,Boolean> img_upload(HttpSession session, @ModelAttribute DiagnosisForm diagnosis_Form) {

        DiagnosisSession diagnosis_session = new DiagnosisSession();
        MultipartFile file = diagnosis_Form.getImage();
        diagnosis_session.setMime_type(diagnosis_Form.getImage().getContentType());

        try{
            diagnosis_session.setImage_bytes(file.getBytes());
        }catch(IOException e){
            e.printStackTrace();
        }
        
        session.setAttribute("DiagnosisSession", diagnosis_session);

        Map<String,Boolean> response = new HashMap<>();

        if(diagnosis_session.getImage_bytes() == null ){
            response.put("status", false);
            return response;
        }

        if(!"image/jpeg".equals(diagnosis_session.getMime_type()) && !"image/png".equals(diagnosis_session.getMime_type())){
            response.put("status", false);
            return response;
        }

        response.put("status",true);
        return response;
    }

    @PostMapping("start")
    public String diagnosis_start(Model model,HttpSession session) {
        DiagnosisSession diagnosis_session = (DiagnosisSession)session.getAttribute("DiagnosisSession");

        String jobId = UUID.randomUUID().toString();
        byte[] image_bytes = null;

        image_bytes = diagnosis_session.getImage_bytes();
        
        if (image_bytes == null) {
            return "redirect:/erorr";
        }
        
        diagnosis_service.execute(jobId,image_bytes,diagnosis_session.getMime_type());
        diagnosis_session.setJobId(jobId);

        return "redirect:/diagnosis/progress/" + jobId;
        
    }
    
    @GetMapping("progress/{jobId}")
    public String diagnosis_progress(HttpSession session, @PathVariable String jobId) {
        DiagnosisSession diagnosis_session = (DiagnosisSession)session.getAttribute("DiagnosisSession");
        String session_jobId = (String)diagnosis_session.getJobId();
        if(!jobId.equals(session_jobId)){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return "/diagnosis/progress";
    }

    @GetMapping("/status/{jobId}")
    @ResponseBody 
    public Map<String, Object> diagnosis_status(HttpSession session, @PathVariable String jobId) {
        DiagnosisSession diagnosis_session = (DiagnosisSession)session.getAttribute("DiagnosisSession");
        String session_jobId = (String)diagnosis_session.getJobId();
        
        Map<String,Object> result = new HashMap<>();
        if(!jobId.equals(session_jobId)){
            result.put("status", "error");
            return result;
        }
        
          
        result.put("status",(String)diagnosis_service.getStatus(jobId));
        return result;
    }

    @GetMapping("/result/{jobId}")
    public String diagnosis_result(Model model, HttpSession session, @PathVariable String jobId) {
        DiagnosisSession diagnosis_session = (DiagnosisSession)session.getAttribute("DiagnosisSession");
        String session_jobId = (String)diagnosis_session.getJobId();

        if(!jobId.equals(session_jobId)){
            return "redirect:/erorr";
        }

        DiagnosisResult result = diagnosis_service.getResult(jobId);

        if(result == null || diagnosis_service.getStatus(jobId) == "ERORR"){
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
        }

        model.addAttribute("result",result);
        return "diagnosis/result";

    }
    
    
    
}
