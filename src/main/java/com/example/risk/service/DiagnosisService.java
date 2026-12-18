package com.example.risk.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.example.risk.model.DiagnosisResult;

import lombok.Getter;

@Service 
@Getter 


public class DiagnosisService {

    private enum job_status{
        WAITING,
        COMPLETE,
        ERROR
    }

    private final Map<String, job_status> job_info = new ConcurrentHashMap<String, job_status>();
    public void execute(String jobId, byte[] image_byte, String mime_type){
    }

    public DiagnosisResult getResult(String jobId){
        return new DiagnosisResult();
    }

    public String getStatus(String jobId){
        return job_info.get(jobId).toString();
    }

    
}
