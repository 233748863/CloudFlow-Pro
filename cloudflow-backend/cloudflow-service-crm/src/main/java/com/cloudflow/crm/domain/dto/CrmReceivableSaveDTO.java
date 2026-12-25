package com.cloudflow.crm.domain.dto;

import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.crm.domain.CrmReceivable;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CrmReceivableSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @JsonSetter("portalPublicVersion")
    @JsonAlias("portal_public_version")
    public void rejectPortalPublicVersion(JsonNode value) { rejectPublication(); }

    @JsonSetter("portalPublishedBy")
    @JsonAlias("portal_published_by")
    public void rejectPortalPublishedBy(JsonNode value) { rejectPublication(); }

    @JsonSetter("portalPublishedTime")
    @JsonAlias("portal_published_time")
    public void rejectPortalPublishedTime(JsonNode value) { rejectPublication(); }

    @JsonSetter("portalFileIds")
    @JsonAlias("portal_file_ids")
    public void rejectPortalFileIds(JsonNode value) { rejectPublication(); }

    private static void rejectPublication() {
        throw new ServiceException("请在财务公开确认入口办理公开或撤回", 400);
    }

    private Long receivableId;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private String receivableNo;
    private String receivableName;
    private BigDecimal plannedAmount;
    private BigDecimal receivedAmount;
    private BigDecimal outstandingAmount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dueDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate receivedDate;
    private String invoiceStatus;
    private Long invoiceId;
    private Long ownerId;
    private String ownerName;
    private String remark;
    private String status;
    private Integer version;

    public CrmReceivable toEntity() {
        CrmReceivable entity = new CrmReceivable();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
