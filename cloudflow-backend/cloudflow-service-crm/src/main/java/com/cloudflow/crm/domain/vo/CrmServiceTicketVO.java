package com.cloudflow.crm.domain.vo;

import com.cloudflow.crm.domain.CrmServiceTicket;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class CrmServiceTicketVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long ticketId;
    private Long tenantId;
    private Long customerId;
    private String customerName;
    private String ticketNo;
    private String ticketTitle;
    private String severity;
    private String issueType;
    private Long ownerId;
    private String ownerName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime openedTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolvedTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueTime;
    private String description;
    private String solution;
    private Long portalContactId;
    private String portalSolution;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime portalSolutionTime;
    private Boolean portalQueue;
    private String attachmentUrl;
    private String status;
    private Long slaPolicyId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime firstResponseDue;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolutionDue;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime firstResponseTime;
    private Integer firstResponseMinutes;
    private Integer resolutionMinutes;
    private Integer slaPausedMinutes;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime pauseStartTime;
    private String slaStatus;
    private Integer responseBreachedFlag;
    private Integer resolutionBreachedFlag;
    private Integer csatScore;
    private String csatComment;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime csatTime;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static CrmServiceTicketVO from(CrmServiceTicket entity) {
        if (entity == null) {
            return null;
        }
        CrmServiceTicketVO vo = new CrmServiceTicketVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
