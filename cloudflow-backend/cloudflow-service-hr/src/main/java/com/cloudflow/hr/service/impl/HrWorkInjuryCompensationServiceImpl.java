package com.cloudflow.hr.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.hr.domain.dto.labor.HrWorkInjuryCompensationDTO;
import com.cloudflow.hr.domain.entity.HrWorkInjuryCompensation;
import com.cloudflow.hr.domain.vo.labor.HrWorkInjuryCompensationVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrWorkInjuryCompensationMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrWorkInjuryAccess;
import com.cloudflow.hr.service.IHrWorkInjuryCompensationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrWorkInjuryCompensationServiceImpl implements IHrWorkInjuryCompensationService {

    private final HrWorkInjuryCompensationMapper compensationMapper;
    private final HrWorkInjuryAccess injuryAccess;
    private final HrDomainGuardService guardService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "新增工伤赔偿", providedSnapshots = true, highRisk = true)
    public Long createCompensation(Long injuryId, HrWorkInjuryCompensationDTO dto) {
        injuryAccess.require(injuryId);
        HrWorkInjuryCompensation compensation = new HrWorkInjuryCompensation();
        applyDto(compensation, dto);
        compensation.setInjuryId(injuryId);
        compensation.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(compensation.getPaymentStatus())) {
            compensation.setPaymentStatus("PLANNED");
        }
        compensation.setDeleted(0);
        compensation.setCreateBy(guardService.currentUserName());
        compensation.setUpdateBy(guardService.currentUserName());
        compensation.setCreateTime(LocalDateTime.now());
        compensation.setUpdateTime(LocalDateTime.now());
        compensationMapper.insert(compensation);
        guardService.writeAuditLog("hr_work_injury_compensation", compensation.getId(), "CREATE", null, compensation);
        return compensation.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新工伤赔偿", providedSnapshots = true, highRisk = true)
    public void updateCompensation(Long compensationId, HrWorkInjuryCompensationDTO dto) {
        HrWorkInjuryCompensation existing = requireRecord(compensationId);
        HrWorkInjuryCompensation snapshot = new HrWorkInjuryCompensation();
        BeanUtils.copyProperties(existing, snapshot);
        applyDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (compensationMapper.updateById(existing) != 1) {
            throw new HrBusinessException("WORK_INJURY_RECORD_CONFLICT", "工伤赔偿记录已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_work_injury_compensation", compensationId, "UPDATE", snapshot, existing);
    }

    @Override
    public List<HrWorkInjuryCompensationVO> listByInjury(Long injuryId) {
        injuryAccess.require(injuryId);
        List<HrWorkInjuryCompensation> rows = compensationMapper.selectByInjury(guardService.currentTenantId(), injuryId);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<HrWorkInjuryCompensationVO> vos = new ArrayList<>(rows.size());
        for (HrWorkInjuryCompensation entity : rows) {
            HrWorkInjuryCompensationVO vo = new HrWorkInjuryCompensationVO();
            BeanUtils.copyProperties(entity, vo);
            String bankAccount = entity.getBankAccount();
            if (StringUtils.hasText(bankAccount)) {
                vo.setBankAccountMasked(mask(bankAccount));
            }
            vos.add(vo);
        }
        return vos;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "标记工伤赔偿已支付", providedSnapshots = true, highRisk = true)
    public void markPaid(Long compensationId) {
        HrWorkInjuryCompensation existing = requireRecord(compensationId);
        HrWorkInjuryCompensation snapshot = new HrWorkInjuryCompensation();
        BeanUtils.copyProperties(existing, snapshot);
        LocalDateTime now = LocalDateTime.now();
        int rows = compensationMapper.markPaid(
                guardService.currentTenantId(), compensationId, now, guardService.currentUserName(), now);
        if (rows == 0) {
            throw new HrBusinessException("COMPENSATION_NOT_FOUND", "赔偿记录不存在：" + compensationId);
        }
        existing.setPaymentStatus("PAID");
        existing.setPaidAt(now);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(now);
        guardService.writeAuditLog("hr_work_injury_compensation", compensationId, "PAY", snapshot, existing);
    }

    private static String mask(String value) {
        if (value == null || value.length() <= 4) {
            return "****";
        }
        return "****" + value.substring(value.length() - 4);
    }

    private HrWorkInjuryCompensation requireRecord(Long id) {
        HrWorkInjuryCompensation record = compensationMapper.selectActiveById(guardService.currentTenantId(), id);
        if (record == null) {
            throw new HrBusinessException("WORK_INJURY_RECORD_NOT_FOUND", "工伤子记录不存在");
        }
        injuryAccess.require(record.getInjuryId());
        return record;
    }

    private void applyDto(HrWorkInjuryCompensation target, HrWorkInjuryCompensationDTO dto) {
        if (dto.getItemType() != null) target.setItemType(dto.getItemType());
        if (dto.getAmount() != null) target.setAmount(dto.getAmount());
        if (dto.getPaymentStatus() != null) target.setPaymentStatus(dto.getPaymentStatus());
        if (dto.getBankAccount() != null) target.setBankAccount(dto.getBankAccount());
        if (dto.getRemark() != null) target.setRemark(dto.getRemark());
    }
}
