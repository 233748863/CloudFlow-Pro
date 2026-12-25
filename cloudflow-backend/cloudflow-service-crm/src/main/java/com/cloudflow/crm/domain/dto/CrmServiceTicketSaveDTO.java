package com.cloudflow.crm.domain.dto;

import com.cloudflow.crm.domain.CrmServiceTicket;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class CrmServiceTicketSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long ticketId;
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
    private LocalDateTime dueTime;
    private String description;
    private String solution;
    private String attachmentUrl;
    private String status;
    private Integer version;

    public CrmServiceTicket toEntity() {
        CrmServiceTicket entity = new CrmServiceTicket();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
