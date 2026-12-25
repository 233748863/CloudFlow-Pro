package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.Visitor;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 访客预约请求/查询参数
 */
@Data
public class VisitorRequest {

    private Long visitorId;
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
    private String visitArea;
    private String carPlate;
    private String belongings;
    private String photoUrl;
    private String passCode;
    private String status;
    private String remark;
    private Integer version;

    public Visitor toEntity() {
        Visitor entity = new Visitor();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
