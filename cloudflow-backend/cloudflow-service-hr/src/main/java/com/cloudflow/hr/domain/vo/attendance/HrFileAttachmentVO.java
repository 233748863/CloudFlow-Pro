package com.cloudflow.hr.domain.vo.attendance;

import lombok.Data;

@Data
public class HrFileAttachmentVO {
    private Long fileId;
    private String fileName;
    private Long fileSize;
    private String fileType;
    private String contentType;
}
