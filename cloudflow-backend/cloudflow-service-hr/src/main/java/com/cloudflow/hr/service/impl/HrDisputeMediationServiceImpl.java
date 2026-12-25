package com.cloudflow.hr.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.hr.domain.dto.dispute.HrDisputeMediationDTO;
import com.cloudflow.hr.domain.entity.HrDisputeMediation;
import com.cloudflow.hr.domain.vo.dispute.HrDisputeMediationVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrDisputeMediationMapper;
import com.cloudflow.hr.mapper.HrLaborDisputeMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrGrievanceAccessService;
import com.cloudflow.hr.service.HrHException;
import com.cloudflow.hr.service.IHrDisputeMediationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrDisputeMediationServiceImpl implements IHrDisputeMediationService {

    private final HrDisputeMediationMapper mediationMapper;
    private final HrLaborDisputeMapper disputeMapper;
    private final HrDomainGuardService guardService;
    private final HrGrievanceAccessService grievanceAccess;

    @Override
    @Audit(name = "新增争议调解记录", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createMediation(Long disputeId, HrDisputeMediationDTO dto) {
        grievanceAccess.assertDisputeAccess(disputeId);
        if (disputeMapper.selectById(disputeId) == null) {
            throw new HrBusinessException("LABOR_DISPUTE_NOT_FOUND", "争议不存在：" + disputeId);
        }
        HrDisputeMediation mediation = new HrDisputeMediation();
        applyDto(mediation, dto);
        mediation.setDisputeId(disputeId);
        mediation.setTenantId(guardService.currentTenantId());
        mediation.setDeleted(0);
        mediation.setCreateBy(guardService.currentUserName());
        mediation.setUpdateBy(guardService.currentUserName());
        mediation.setCreateTime(LocalDateTime.now());
        mediation.setUpdateTime(LocalDateTime.now());
        mediationMapper.insert(mediation);
        guardService.writeAuditLog("hr_dispute_mediation", mediation.getId(), "CREATE", null, mediation);
        return mediation.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新争议调解", providedSnapshots = true, highRisk = true)
    public void updateMediation(Long mediationId, HrDisputeMediationDTO dto) {
        HrDisputeMediation existing = mediationMapper.selectById(mediationId);
        if (existing == null || Integer.valueOf(1).equals(existing.getDeleted())
                || !Objects.equals(existing.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("MEDIATION_NOT_FOUND", "调解记录不存在");
        }
        grievanceAccess.assertDisputeAccess(existing.getDisputeId());
        HrDisputeMediation snapshot = new HrDisputeMediation();
        BeanUtils.copyProperties(existing, snapshot);
        applyDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (mediationMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "调解记录已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_dispute_mediation", mediationId, "UPDATE", snapshot, existing);
    }

    @Override
    public PageResult<HrDisputeMediationVO> listByDispute(Long disputeId) {
        grievanceAccess.assertDisputeAccess(disputeId);
        List<HrDisputeMediation> rows = mediationMapper.selectByDispute(guardService.currentTenantId(), disputeId);
        List<HrDisputeMediationVO> items = rows.stream().map(this::toVO).toList();
        return PageResult.of(items, items.size(), 1, Math.max(items.size(), 20));
    }

    private void applyDto(HrDisputeMediation target, HrDisputeMediationDTO dto) {
        if (dto.getMediatorId() != null) target.setMediatorId(dto.getMediatorId());
        if (dto.getMediationDate() != null) target.setMediationDate(dto.getMediationDate());
        if (dto.getLocation() != null) target.setLocation(dto.getLocation());
        if (dto.getProcessSummary() != null) target.setProcessSummary(dto.getProcessSummary());
        if (dto.getResult() != null) target.setResult(dto.getResult());
        if (dto.getAgreementUrl() != null) target.setAgreementUrl(dto.getAgreementUrl());
        if (dto.getSignedAt() != null) target.setSignedAt(dto.getSignedAt());
    }

    private HrDisputeMediationVO toVO(HrDisputeMediation entity) {
        HrDisputeMediationVO vo = new HrDisputeMediationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
