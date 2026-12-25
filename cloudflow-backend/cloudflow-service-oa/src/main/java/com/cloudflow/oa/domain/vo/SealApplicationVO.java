package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSealApplication;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 用印申请视图对象
 */
@Data
public class SealApplicationVO {

    private Long id;
    private Long tenantId;
    private String instanceId;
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

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualBorrowTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualReturnTime;

    private Long handlerId;
    private String handlerName;
    private String attachmentUrl;
    private String status;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static SealApplicationVO from(OaSealApplication entity) {
        if (entity == null) {
            return null;
        }
        SealApplicationVO vo = new SealApplicationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
