package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.BusinessTrip;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 出差申请视图对象
 */
@Data
public class BusinessTripVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String instanceId;
    private Long userId;
    private String userName;
    private String tripNo;
    private String departure;
    private String destination;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    private BigDecimal tripDays;
    private String transportType;
    private BigDecimal estimatedCost;
    private String accommodation;
    private String contactPhone;
    private String emergencyContact;
    private String emergencyPhone;
    private String projectName;
    private Long projectId;
    private Long customerId;
    private String customerName;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    private String companions;
    private String reason;
    private String itinerary;
    private String attachmentUrl;
    private String status;
    private Long deptId;
    private String deptName;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static BusinessTripVO from(BusinessTrip entity) {
        if (entity == null) {
            return null;
        }
        BusinessTripVO vo = new BusinessTripVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
