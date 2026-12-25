package com.cloudflow.oa.service.impl;

import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.BusinessTrip;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.BusinessTripMapper;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 出差申请统一工作流参与者与审批结果处理器。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessTripApprovalHandler implements OaApprovalParticipant {

    private static final String EVENT_TRIP_APPROVED = "OA_BUSINESS_TRIP_APPROVED";

    private final BusinessTripMapper businessTripMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;
    private final OutboxPublisher outboxPublisher;
    private final ObjectMapper objectMapper;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.BUSINESS_TRIP;
    }

    @Override
    public String currentInstance(Long businessId) {
        BusinessTrip trip = businessTripMapper.selectById(businessId);
        return trip == null ? null : trip.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = businessTripMapper.bindInstance(
                request.getBusinessId(),
                request.getReservation(),
                instanceId,
                LocalDateTime.now());
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleApproved(ApprovalResultDTO dto) {
        if (updateStatus(dto, "APPROVED")) {
            BusinessTrip trip = businessTripMapper.selectById(dto.getBusinessId());
            if (trip != null) {
                publishTripApprovedEvent(trip);
            }
        }
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        updateStatus(dto, "REJECTED");
    }

    private boolean updateStatus(ApprovalResultDTO dto, String status) {
        int updated = businessTripMapper.updateStatusByInstance(
                dto.getBusinessId(),
                dto.getProcessInstanceId(),
                status,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
        if (updated <= 0) {
            BusinessTrip trip = businessTripMapper.selectById(dto.getBusinessId());
            if (trip == null) {
                throw new IllegalStateException("未找到出差申请记录，businessId=" + dto.getBusinessId());
            }
            if (OaWorkflowBridgeServiceImpl.isReservationToken(trip.getInstanceId())) {
                oaWorkflowBridgeService.matches(trip.getInstanceId(), dto);
            }
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "出差申请", dto.getBusinessId(), trip.getInstanceId(), dto.getProcessInstanceId())) {
                return false;
            }
            throw new IllegalStateException("出差申请审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("出差申请审批结果已回写: businessId={}, status={}, instanceId={}",
                dto.getBusinessId(), status, dto.getProcessInstanceId());
        return true;
    }

    private void publishTripApprovedEvent(BusinessTrip trip) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tenantId", trip.getTenantId());
        payload.put("tripId", trip.getId());
        payload.put("tripNo", trip.getTripNo());
        payload.put("userId", trip.getUserId());
        payload.put("userName", trip.getUserName());
        payload.put("startDate", trip.getStartDate() != null ? trip.getStartDate().toString() : null);
        payload.put("endDate", trip.getEndDate() != null ? trip.getEndDate().toString() : null);
        payload.put("tripDays", trip.getTripDays());
        payload.put("destination", trip.getDestination());
        try {
            outboxPublisher.publish(BusinessEventEnvelope.builder()
                    .eventType(EVENT_TRIP_APPROVED)
                    .sourceModule("cloudflow-oa")
                    .sourceId(trip.getId())
                    .tenantId(trip.getTenantId())
                    .payload(objectMapper.writeValueAsString(payload))
                    .build());
        } catch (Exception ex) {
            throw new IllegalStateException("出差审批通过事件写入发件箱失败，tripId=" + trip.getId(), ex);
        }
    }
}
