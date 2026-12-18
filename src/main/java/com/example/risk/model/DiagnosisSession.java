package com.example.risk.model;

import org.springframework.web.multipart.MultipartFile;

import lombok.Data;

@Data 
public class DiagnosisSession {
    private byte[] image_bytes;
    private String mime_type;
    private String jobId;
}
