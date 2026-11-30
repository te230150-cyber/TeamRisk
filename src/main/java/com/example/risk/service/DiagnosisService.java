package com.example.risk.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.Getter;

@Service 
@Getter 


public class DiagnosisService {

    private enum job_status{
        WAITING,
        RUNNNIG,
        COMPLETE,
        ERROR
    }

    private final Map<String, job_status> job_info = new ConcurrentHashMap<String, job_status>();
    public boolean execute(String jobId, MultipartFile file){
        boolean result = true;
        return result;
    }

    public String getStatus(String jobId){
        return job_info.get(jobId).toString();
    }
}
