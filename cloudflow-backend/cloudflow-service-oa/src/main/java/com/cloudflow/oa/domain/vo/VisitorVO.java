package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.Visitor;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 访客预约视图对象
 */
@Data
public class VisitorVO {

    private Long visitorId;
    private Long tenantId;
    private String visitorName;
    private String visitorPhone;
    private String visitorCompany;
    private Integer visitorCount;
    private String idCard;
    private String visitReason;
    private Long hostId;
    private String hostName;
    private String hostDept;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate visitDate;

    private String visitTimeStart;
    private String visitTimeEnd;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualArrive;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualLeave;

    private String visitArea;
    private String carPlate;
    private String belongings;
    private String photoUrl;
    private String passCode;
    private String processInstanceId;
    private String status;
    private String remark;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Boolean canViewPlaintext;

    public static VisitorVO from(Visitor entity) {
        if (entity == null) {
            return null;
        }
        VisitorVO vo = new VisitorVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
