package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.domain.dto.labor.HrWorkInjuryDTO;
import com.cloudflow.hr.domain.dto.labor.HrWorkInjuryQueryDTO;
import com.cloudflow.hr.domain.entity.HrWorkInjury;
import com.cloudflow.hr.domain.vo.labor.HrWorkInjuryListVO;
import com.cloudflow.hr.domain.vo.labor.HrWorkInjuryVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrWorkInjuryMapper;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.HrHSupport;
import com.cloudflow.hr.service.HrOrgDirectoryService;
import com.cloudflow.hr.service.HrRuleSupport;
import com.cloudflow.hr.service.HrWorkInjuryAccess;
import com.cloudflow.hr.service.HrWorkflowBridgeService;
import com.cloudflow.hr.service.IHrWorkInjuryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrWorkInjuryServiceImpl implements IHrWorkInjuryService {

    private final HrWorkInjuryMapper injuryMapper;
    private final WorkflowServiceClient workflowServiceClient;
    private final ObjectMapper objectMapper;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final HrHSupport hrSupport;
    private final HrEssSupport essSupport;
    private final HrWorkInjuryAccess injuryAccess;
    private final HrRuleSupport ruleSupport;
    private final HrOrgDirectoryService orgDirectoryService;
    private final HrWorkflowBridgeService workflowBridgeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createInjury(HrWorkInjuryDTO dto) {
        validateIncident(dto);
        HrWorkInjury injury = objectMapper.convertValue(dto, HrWorkInjury.class);
        injury.setTenantId(currentTenantId());
        if (!StringUtils.hasText(injury.getInjuryNo())) {
            injury.setInjuryNo("WI-" + System.currentTimeMillis());
        }
        injury.setStatus("REPORTED");
        injury.setDeleted(0);
        injury.setVersion(0);
        injury.setCreateBy(currentUserName());
        injury.setUpdateBy(currentUserName());
        injury.setCreateTime(LocalDateTime.now());
        injury.setUpdateTime(LocalDateTime.now());
        injuryMapper.insert(injury);
        return injury.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新工伤")
    public void updateInjury(Long injuryId, HrWorkInjuryDTO dto) {
        HrWorkInjury injury = injuryAccess.requireForUpdate(injuryId);
        if (!List.of("REPORTED", "INVESTIGATING").contains(injury.getStatus())) {
            throw new HrBusinessException("WORK_INJURY_STATUS_INVALID", "仅待认定的工伤记录可修改");
        }
        validateIncident(dto);
        if (dto.getEmployeeId() != null) {
            injury.setEmployeeId(dto.getEmployeeId());
        }
        if (dto.getDeptId() != null) {
            injury.setDeptId(dto.getDeptId());
        }
        if (dto.getOccurredAt() != null) {
            injury.setOccurredAt(dto.getOccurredAt());
        }
        if (dto.getLocation() != null) {
            injury.setLocation(dto.getLocation());
        }
        if (dto.getEventDescription() != null) {
            injury.setEventDescription(dto.getEventDescription());
        }
        if (dto.getInjuryPart() != null) {
            injury.setInjuryPart(dto.getInjuryPart());
        }
        if (dto.getInjuryLevel() != null) {
            injury.setInjuryLevel(dto.getInjuryLevel());
        }
        injury.setUpdateBy(currentUserName());
        injury.setUpdateTime(LocalDateTime.now());
        if (injuryMapper.updateById(injury) != 1) {
            throw new HrBusinessException("WORK_INJURY_CONFLICT", "工伤记录已被并发修改");
        }
    }

    @Override
    public PageResult<HrWorkInjuryListVO> page(HrWorkInjuryQueryDTO query) {
        long pageNum = query != null && query.getPageNum() != null ? query.getPageNum() : 1L;
        long pageSize = query != null && query.getPageSize() != null ? query.getPageSize() : 20L;
        Page<HrWorkInjury> result = injuryAccess.selectScopedPage(
                pageNum,
                pageSize,
                query == null ? null : query.getEmployeeId(),
                query == null ? null : query.getStatus(),
                query == null ? null : query.getInjuryLevel(),
                query == null ? null : query.getInjuryNo());
        return toListPage(result);
    }

    @Override
    public PageResult<HrWorkInjuryListVO> listMine(HrWorkInjuryQueryDTO query) {
        long pageNum = query != null && query.getPageNum() != null ? query.getPageNum() : 1L;
        long pageSize = query != null && query.getPageSize() != null ? query.getPageSize() : 20L;
        Page<HrWorkInjury> result = injuryAccess.selectScopedPage(
                pageNum,
                pageSize,
                essSupport.currentEmployeeId(),
                query == null ? null : query.getStatus(),
                query == null ? null : query.getInjuryLevel(),
                query == null ? null : query.getInjuryNo());
        return toListPage(result);
    }

    @Override
    public HrWorkInjuryVO get(Long injuryId) {
        HrWorkInjury entity = injuryAccess.require(injuryId);
        HrWorkInjuryVO result = objectMapper.convertValue(entity, HrWorkInjuryVO.class);
        if (result.getDeptId() != null) {
            result.setDeptName(orgDirectoryService.findDeptName(currentTenantId(), result.getDeptId()));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String submitDetermination(Long injuryId) {
        HrWorkInjury injury = injuryAccess.requireForUpdate(injuryId);
        if (!"REPORTED".equals(injury.getStatus()) && !"INVESTIGATING".equals(injury.getStatus())) {
            throw new HrBusinessException("WORK_INJURY_STATUS_INVALID",
                    "状态 " + injury.getStatus() + " 不允许发起认定");
        }
        LocalDateTime now = LocalDateTime.now();
        if (injuryMapper.markDetermining(currentTenantId(), injuryId, injury.getStatus(), now) != 1) {
            throw new HrBusinessException("WORK_INJURY_STATUS_INVALID", "工伤状态已变更，请刷新后重试");
        }
        String processKey = runtimeSysConfigService.getString(
                SysConfigKeys.HR_INJURY_DETERMINATION_PROCESS_KEY,
                "wf_hr_work_injury");
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("injuryId", injury.getId());
        vars.put("employeeId", injury.getEmployeeId());
        vars.put("injuryLevel", injury.getInjuryLevel());
        Long startUserId = hrSupport.linkedUser(hrSupport.employee(injury.getEmployeeId()));
        String reservation = workflowBridgeService.submitApproval(
                "HR_WORK_INJURY",
                injury.getId(),
                injury.getInjuryNo(),
                processKey,
                "工伤认定-" + injury.getInjuryNo(),
                startUserId,
                vars);
        workflowBridgeService.bindInstance(currentTenantId(), "HR_WORK_INJURY", injury.getId(), "", reservation);
        return reservation;
    }

    public void startWorkInjuryWorkflow(HrWorkInjury injury) {
        ProcessStartDTO dto = new ProcessStartDTO();
        dto.setTenantId(injury.getTenantId());
        dto.setProcessDefinitionKey(runtimeSysConfigService.getString(
                SysConfigKeys.HR_INJURY_DETERMINATION_PROCESS_KEY,
                "wf_hr_work_injury"));
        dto.setBusinessType("HR_WORK_INJURY");
        dto.setBusinessId(injury.getId());
        dto.setBusinessNo(injury.getInjuryNo());
        dto.setProcessTitle("工伤认定-" + injury.getInjuryNo());
        dto.setStartUserId(hrSupport.linkedUser(hrSupport.employee(injury.getEmployeeId())));
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("injuryId", injury.getId());
        vars.put("employeeId", injury.getEmployeeId());
        vars.put("injuryLevel", injury.getInjuryLevel());
        dto.setVariables(vars);
        R<String> response = workflowServiceClient.startProcess(dto);
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String msg = response == null ? "Workflow service unavailable" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED", "工伤认定审批启动失败：" + msg);
        }
        workflowBridgeService.bindInstance(currentTenantId(), "HR_WORK_INJURY", injury.getId(), "", response.getData());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long injuryId, String reason) {
        injuryAccess.requireForUpdate(injuryId);
        if (reason != null && reason.length() > 500) {
            throw new HrBusinessException("INVALID_CLOSE_REASON", "结案原因最多500字");
        }
        injuryMapper.closeInjury(currentTenantId(), injuryId, reason, LocalDateTime.now(), currentUserName());
    }

    private long currentTenantId() {
        return HrRuleSupport.tenantId();
    }

    private void validateIncident(HrWorkInjuryDTO dto) {
        ruleSupport.assertEmployeeScope(dto.getEmployeeId());
        if (dto.getDeptId() != null && !orgDirectoryService.activeDepartmentExists(currentTenantId(), dto.getDeptId())) {
            throw new HrBusinessException("INVALID_DEPARTMENT", "事发部门不存在或已停用");
        }
    }

    private PageResult<HrWorkInjuryListVO> toListPage(Page<HrWorkInjury> page) {
        List<HrWorkInjuryListVO> items = new ArrayList<>();
        for (HrWorkInjury row : page.getRecords()) {
            items.add(objectMapper.convertValue(row, HrWorkInjuryListVO.class));
        }
        List<Long> departmentIds = items.stream()
                .map(HrWorkInjuryListVO::getDeptId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (!departmentIds.isEmpty()) {
            Map<Long, String> departments = orgDirectoryService.findDeptNames(currentTenantId(), departmentIds);
            for (HrWorkInjuryListVO row : items) {
                String deptName = departments.get(row.getDeptId());
                if (deptName != null) {
                    row.setDeptName(deptName);
                }
            }
        }
        return PageResult.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    private String currentUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }
}
