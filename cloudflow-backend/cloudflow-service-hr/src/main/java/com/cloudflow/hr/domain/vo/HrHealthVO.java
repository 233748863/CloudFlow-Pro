package com.cloudflow.hr.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrHealthVO {
    private String status;
    private String service;
    private LocalDateTime timestamp;
    private String message;
}
