package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSealApplication;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 用印申请请求/查询参数
 */
@Data
public class SealApplicationRequest {

    private Long id;
    private String applicationNo;
    private Long contractId;
    private String contractNo;
    private Long sealId;
    private String sealName;
    private Long userId;
    private String userName;
    private Long deptId;
    private String deptName;
    private String documentName;
    private String useScene;
    private Integer copyCount;
    private String purpose;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectedBorrowTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectedReturnTime;

    private String attachmentUrl;
    private String status;
    private Integer version;

    public OaSealApplication toEntity() {
        OaSealApplication entity = new OaSealApplication();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
