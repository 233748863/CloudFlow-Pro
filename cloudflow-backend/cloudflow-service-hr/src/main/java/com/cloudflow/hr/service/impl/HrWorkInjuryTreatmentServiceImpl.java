package com.cloudflow.hr.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.hr.domain.dto.labor.HrWorkInjuryTreatmentDTO;
import com.cloudflow.hr.domain.entity.HrWorkInjuryTreatment;
import com.cloudflow.hr.domain.vo.labor.HrWorkInjuryTreatmentVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrWorkInjuryTreatmentMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrWorkInjuryAccess;
import com.cloudflow.hr.service.IHrWorkInjuryTreatmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrWorkInjuryTreatmentServiceImpl implements IHrWorkInjuryTreatmentService {

    private final HrWorkInjuryTreatmentMapper treatmentMapper;
    private final HrWorkInjuryAccess injuryAccess;
    private final HrDomainGuardService guardService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "新增工伤治疗", providedSnapshots = true)
    public Long createTreatment(Long injuryId, HrWorkInjuryTreatmentDTO dto) {
        injuryAccess.require(injuryId);
        HrWorkInjuryTreatment treatment = new HrWorkInjuryTreatment();
        applyDto(treatment, dto);
        treatment.setInjuryId(injuryId);
        treatment.setTenantId(guardService.currentTenantId());
        treatment.setDeleted(0);
        treatment.setCreateBy(guardService.currentUserName());
        treatment.setUpdateBy(guardService.currentUserName());
        treatment.setCreateTime(LocalDateTime.now());
        treatment.setUpdateTime(LocalDateTime.now());
        treatmentMapper.insert(treatment);
        guardService.writeAuditLog("hr_work_injury_treatment", treatment.getId(), "CREATE", null, treatment);
        return treatment.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新工伤治疗", providedSnapshots = true)
    public void updateTreatment(Long treatmentId, HrWorkInjuryTreatmentDTO dto) {
        HrWorkInjuryTreatment existing = requireRecord(treatmentId);
        HrWorkInjuryTreatment snapshot = new HrWorkInjuryTreatment();
        BeanUtils.copyProperties(existing, snapshot);
        applyDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (treatmentMapper.updateById(existing) != 1) {
            throw new HrBusinessException("WORK_INJURY_RECORD_CONFLICT", "工伤医疗记录已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_work_injury_treatment", treatmentId, "UPDATE", snapshot, existing);
    }

    @Override
    public List<HrWorkInjuryTreatmentVO> listByInjury(Long injuryId) {
        injuryAccess.require(injuryId);
        List<HrWorkInjuryTreatment> rows = treatmentMapper.selectByInjury(guardService.currentTenantId(), injuryId);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        return rows.stream().map(this::toVO).toList();
    }

    private HrWorkInjuryTreatment requireRecord(Long id) {
        HrWorkInjuryTreatment record = treatmentMapper.selectActiveById(guardService.currentTenantId(), id);
        if (record == null) {
            throw new HrBusinessException("WORK_INJURY_RECORD_NOT_FOUND", "工伤子记录不存在");
        }
        injuryAccess.require(record.getInjuryId());
        return record;
    }

    private void applyDto(HrWorkInjuryTreatment target, HrWorkInjuryTreatmentDTO dto) {
        if (dto.getHospitalName() != null) target.setHospitalName(dto.getHospitalName());
        if (dto.getAdmitDate() != null) target.setAdmitDate(dto.getAdmitDate());
        if (dto.getDischargeDate() != null) target.setDischargeDate(dto.getDischargeDate());
        if (dto.getTotalCost() != null) target.setTotalCost(dto.getTotalCost());
        if (dto.getInsuranceCovered() != null) target.setInsuranceCovered(dto.getInsuranceCovered());
        if (dto.getSelfPaid() != null) target.setSelfPaid(dto.getSelfPaid());
        if (dto.getDiagnosis() != null) target.setDiagnosis(dto.getDiagnosis());
        if (dto.getTreatmentSummary() != null) target.setTreatmentSummary(dto.getTreatmentSummary());
        if (dto.getReceipts() != null) target.setReceipts(dto.getReceipts());
    }

    private HrWorkInjuryTreatmentVO toVO(HrWorkInjuryTreatment entity) {
        HrWorkInjuryTreatmentVO vo = new HrWorkInjuryTreatmentVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
