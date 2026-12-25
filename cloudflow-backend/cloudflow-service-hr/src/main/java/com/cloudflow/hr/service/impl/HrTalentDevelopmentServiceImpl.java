package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.hr.domain.dto.talent.HrTalentDevelopmentActionDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentDevelopmentActionQueryDTO;
import com.cloudflow.hr.domain.entity.HrTalentDevelopmentAction;
import com.cloudflow.hr.domain.vo.talent.HrTalentDevelopmentActionVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrTalentDevelopmentActionMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrHException;
import com.cloudflow.hr.service.IHrTalentDevelopmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrTalentDevelopmentServiceImpl implements IHrTalentDevelopmentService {

    private final HrTalentDevelopmentActionMapper actionMapper;
    private final HrDomainGuardService guardService;

    @Override
    @Audit(name = "新增培养行动", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createAction(HrTalentDevelopmentActionDTO dto) {
        HrTalentDevelopmentAction action = new HrTalentDevelopmentAction();
        applyActionDto(action, dto);
        action.setTenantId(guardService.currentTenantId());
        action.setStatus(StringUtils.hasText(action.getStatus()) ? action.getStatus() : "PLANNED");
        action.setDeleted(0);
        action.setCreateBy(guardService.currentUserName());
        action.setUpdateBy(guardService.currentUserName());
        action.setCreateTime(LocalDateTime.now());
        action.setUpdateTime(LocalDateTime.now());
        actionMapper.insert(action);
        guardService.writeAuditLog("hr_talent_development_action", action.getId(), "CREATE", null, action);
        return action.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新发展行动", providedSnapshots = true)
    public void updateAction(Long actionId, HrTalentDevelopmentActionDTO dto) {
        HrTalentDevelopmentAction existing = requireAction(actionId);
        HrTalentDevelopmentAction snapshot = new HrTalentDevelopmentAction();
        BeanUtils.copyProperties(existing, snapshot);
        applyActionDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (actionMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "培养行动已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_development_action", actionId, "UPDATE", snapshot, existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "删除培养行动", providedSnapshots = true, highRisk = true)
    public void deleteAction(Long actionId) {
        HrTalentDevelopmentAction existing = findAction(actionId);
        if (existing == null) {
            return;
        }
        HrTalentDevelopmentAction snapshot = new HrTalentDevelopmentAction();
        BeanUtils.copyProperties(existing, snapshot);
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (actionMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "培养行动已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_development_action", actionId, "DELETE", snapshot, null);
    }

    @Override
    public PageResult<HrTalentDevelopmentActionVO> pageActions(HrTalentDevelopmentActionQueryDTO query) {
        int pageNum = (query == null || query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query == null || query.getPageSize() == null || query.getPageSize() < 1)
                ? 20 : Math.min(query.getPageSize(), 200);
        IPage<HrTalentDevelopmentAction> page = actionMapper.selectActionPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getEmployeeId(),
                query == null ? null : query.getSourceReviewId(),
                query == null ? null : query.getSourcePoolId(),
                trimOrNull(query == null ? null : query.getActionType()),
                trimOrNull(query == null ? null : query.getStatus()),
                query == null ? null : query.getOwnerId());
        List<HrTalentDevelopmentActionVO> items = page.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeAction(Long actionId, BigDecimal evaluationScore, String evaluationNotes) {
        HrTalentDevelopmentAction action = requireAction(actionId);
        if (!"ONGOING".equals(action.getStatus()) && !"PLANNED".equals(action.getStatus())
                && !"IN_PROGRESS".equals(action.getStatus())) {
            throw new HrBusinessException("ACTION_STATUS_INVALID",
                    "培养行动状态 " + action.getStatus() + " 不允许完成回填");
        }
        UpdateWrapper<HrTalentDevelopmentAction> uw = new UpdateWrapper<>();
        uw.eq("id", actionId).eq("tenant_id", guardService.currentTenantId())
                .set("status", "COMPLETED")
                .set("evaluation_score", evaluationScore)
                .set("evaluation_notes", evaluationNotes)
                .set("update_by", guardService.currentUserName())
                .set("update_time", LocalDateTime.now());
        actionMapper.update(null, uw);
    }

    private HrTalentDevelopmentAction findAction(Long actionId) {
        if (actionId == null) {
            return null;
        }
        HrTalentDevelopmentAction action = actionMapper.selectById(actionId);
        if (action == null || Integer.valueOf(1).equals(action.getDeleted())
                || !Objects.equals(action.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return action;
    }

    private HrTalentDevelopmentAction requireAction(Long actionId) {
        HrTalentDevelopmentAction action = findAction(actionId);
        if (action == null) {
            throw new HrBusinessException("ACTION_NOT_FOUND", "培养行动不存在：" + actionId);
        }
        return action;
    }

    private void applyActionDto(HrTalentDevelopmentAction target, HrTalentDevelopmentActionDTO dto) {
        if (dto.getEmployeeId() != null) target.setEmployeeId(dto.getEmployeeId());
        if (dto.getSourceReviewId() != null) target.setSourceReviewId(dto.getSourceReviewId());
        if (dto.getSourcePoolId() != null) target.setSourcePoolId(dto.getSourcePoolId());
        if (dto.getActionType() != null) target.setActionType(dto.getActionType());
        if (dto.getActionName() != null) target.setActionName(dto.getActionName());
        if (dto.getMentorId() != null) target.setMentorId(dto.getMentorId());
        if (dto.getOwnerId() != null) target.setOwnerId(dto.getOwnerId());
        if (dto.getStartDate() != null) target.setStartDate(dto.getStartDate());
        if (dto.getEndDate() != null) target.setEndDate(dto.getEndDate());
        if (dto.getTrainingSessionId() != null) target.setTrainingSessionId(dto.getTrainingSessionId());
        if (dto.getStatus() != null) target.setStatus(dto.getStatus());
        if (dto.getDescription() != null) target.setDescription(dto.getDescription());
    }

    private HrTalentDevelopmentActionVO toVO(HrTalentDevelopmentAction entity) {
        HrTalentDevelopmentActionVO vo = new HrTalentDevelopmentActionVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
