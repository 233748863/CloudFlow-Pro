package com.cloudflow.hr.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.hr.domain.dto.dispute.HrDisputeArbitrationDTO;
import com.cloudflow.hr.domain.entity.HrDisputeArbitration;
import com.cloudflow.hr.domain.vo.dispute.HrDisputeArbitrationVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrDisputeArbitrationMapper;
import com.cloudflow.hr.mapper.HrLaborDisputeMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrGrievanceAccessService;
import com.cloudflow.hr.service.HrHException;
import com.cloudflow.hr.service.IHrDisputeArbitrationService;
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
public class HrDisputeArbitrationServiceImpl implements IHrDisputeArbitrationService {

    private final HrDisputeArbitrationMapper arbitrationMapper;
    private final HrLaborDisputeMapper disputeMapper;
    private final HrDomainGuardService guardService;
    private final HrGrievanceAccessService grievanceAccess;

    @Override
    @Audit(name = "新增争议仲裁记录", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createArbitration(Long disputeId, HrDisputeArbitrationDTO dto) {
        grievanceAccess.assertDisputeAccess(disputeId);
        if (disputeMapper.selectById(disputeId) == null) {
            throw new HrBusinessException("LABOR_DISPUTE_NOT_FOUND", "争议不存在：" + disputeId);
        }
        HrDisputeArbitration arbitration = new HrDisputeArbitration();
        applyDto(arbitration, dto);
        arbitration.setDisputeId(disputeId);
        arbitration.setTenantId(guardService.currentTenantId());
        arbitration.setDeleted(0);
        arbitration.setCreateBy(guardService.currentUserName());
        arbitration.setUpdateBy(guardService.currentUserName());
        arbitration.setCreateTime(LocalDateTime.now());
        arbitration.setUpdateTime(LocalDateTime.now());
        arbitrationMapper.insert(arbitration);
        guardService.writeAuditLog("hr_dispute_arbitration", arbitration.getId(), "CREATE", null, arbitration);
        return arbitration.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新争议仲裁", providedSnapshots = true, highRisk = true)
    public void updateArbitration(Long arbitrationId, HrDisputeArbitrationDTO dto) {
        HrDisputeArbitration existing = arbitrationMapper.selectById(arbitrationId);
        if (existing == null || Integer.valueOf(1).equals(existing.getDeleted())
                || !Objects.equals(existing.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("ARBITRATION_NOT_FOUND", "仲裁记录不存在");
        }
        grievanceAccess.assertDisputeAccess(existing.getDisputeId());
        HrDisputeArbitration snapshot = new HrDisputeArbitration();
        BeanUtils.copyProperties(existing, snapshot);
        applyDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (arbitrationMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "仲裁记录已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_dispute_arbitration", arbitrationId, "UPDATE", snapshot, existing);
    }

    @Override
    public PageResult<HrDisputeArbitrationVO> listByDispute(Long disputeId) {
        grievanceAccess.assertDisputeAccess(disputeId);
        List<HrDisputeArbitration> rows = arbitrationMapper.selectByDispute(guardService.currentTenantId(), disputeId);
        List<HrDisputeArbitrationVO> items = rows.stream().map(this::toVO).toList();
        return PageResult.of(items, items.size(), 1, Math.max(items.size(), 20));
    }

    private void applyDto(HrDisputeArbitration target, HrDisputeArbitrationDTO dto) {
        if (dto.getArbitrationCommittee() != null) target.setArbitrationCommittee(dto.getArbitrationCommittee());
        if (dto.getCaseNo() != null) target.setCaseNo(dto.getCaseNo());
        if (dto.getAcceptedAt() != null) target.setAcceptedAt(dto.getAcceptedAt());
        if (dto.getHearingDates() != null) target.setHearingDates(dto.getHearingDates());
        if (dto.getAwardNo() != null) target.setAwardNo(dto.getAwardNo());
        if (dto.getAwardResult() != null) target.setAwardResult(dto.getAwardResult());
        if (dto.getAwardAmount() != null) target.setAwardAmount(dto.getAwardAmount());
        if (dto.getEffectiveDate() != null) target.setEffectiveDate(dto.getEffectiveDate());
        if (dto.getAwardDocUrl() != null) target.setAwardDocUrl(dto.getAwardDocUrl());
    }

    private HrDisputeArbitrationVO toVO(HrDisputeArbitration entity) {
        HrDisputeArbitrationVO vo = new HrDisputeArbitrationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
