package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.hr.domain.dto.HrAttendanceAppealPayload;
import com.cloudflow.hr.domain.dto.attendance.HrAttendanceCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrAttendanceAppeal;
import com.cloudflow.hr.domain.entity.HrAttendanceRecord;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceAppealVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrAttendanceAppealMapper;
import com.cloudflow.hr.mapper.HrAttendanceRecordMapper;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.HrOrgDirectoryService;
import com.cloudflow.hr.service.HrRuleSupport;
import com.cloudflow.hr.service.HrWorkflowBridgeService;
import com.cloudflow.hr.service.IHrAttendanceAppealService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.cloudflow.hr.service.HrRuleSupport.flag;
import static com.cloudflow.hr.service.HrRuleSupport.tenantId;
import static com.cloudflow.hr.service.HrRuleSupport.userName;

@Service
@RequiredArgsConstructor
public class HrAttendanceAppealServiceImpl implements IHrAttendanceAppealService {

    private final HrAttendanceAppealMapper appealMapper;
    private final HrAttendanceRecordMapper attendanceRecordMapper;
    private final HrOrgDirectoryService orgDirectoryService;
    private final HrWorkflowBridgeService workflowBridgeService;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final HrRuleSupport support;
    private final HrEssSupport essSupport;
    private final ObjectMapper objectMapper;

    @Override
    public PageResult<HrAttendanceAppealVO> pageAppeals(HrAttendanceCommonQueryDTO query) {
        long pageNum = query != null && query.getPageNum() != null ? query.getPageNum() : 1L;
        long pageSize = query != null && query.getPageSize() != null ? query.getPageSize() : 20L;
        Page<HrAttendanceAppeal> page = appealMapper.selectPageByCondition(
                new Page<>(pageNum, pageSize), tenantId(), query);
        List<HrAttendanceAppealVO> items = new ArrayList<>(page.getRecords().size());
        for (HrAttendanceAppeal appeal : page.getRecords()) {
            items.add(objectMapper.convertValue(appeal, HrAttendanceAppealVO.class));
        }
        return PageResult.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public List<HrAttendanceAppealVO> ownAppeals() {
        Long employeeId = essSupport.currentEmployeeId();
        return appealMapper.selectByEmployeeOrderDesc(tenantId(), employeeId).stream()
                .map(appeal -> objectMapper.convertValue(appeal, HrAttendanceAppealVO.class))
                .toList();
    }

    @Override
    public Long submit(HrAttendanceAppealPayload payload) {
        if (payload == null || payload.getAttendanceDate() == null || payload.getAttendanceRecordId() == null
                || !StringUtils.hasText(payload.getExceptionType()) || !StringUtils.hasText(payload.getReason())) {
            throw new HrBusinessException("INVALID_APPEAL", "考勤日期、日结论、异常类型及申诉原因不能为空");
        }
        support.assertEmployeeScope(payload.getEmployeeId());
        return support.locked("attendance-appeal-submit:" + payload.getAttendanceRecordId(), () -> {
            HrAttendanceRecord record = attendanceRecordMapper.selectById(payload.getAttendanceRecordId());
            if (record == null || flag(record.getDeleted()) || !Objects.equals(record.getTenantId(), tenantId())
                    || !Objects.equals(record.getEmployeeId(), payload.getEmployeeId())
                    || !Objects.equals(record.getAttendanceDate(), payload.getAttendanceDate())) {
                throw new HrBusinessException("INVALID_APPEAL_RECORD", "申诉员工、日期与日考勤结论不匹配");
            }
            if (appealMapper.countPendingByRecordId(tenantId(), record.getId()) > 0) {
                throw new HrBusinessException("APPEAL_PENDING", "该日考勤已有待处理或审批中申诉");
            }
            if (payload.getExpectedCheckIn() != null && payload.getExpectedCheckOut() != null
                    && !payload.getExpectedCheckOut().isAfter(payload.getExpectedCheckIn())) {
                throw new HrBusinessException("INVALID_APPEAL_TIME", "补卡下班时间须晚于上班时间");
            }
            HrEmployee employee = support.employee(payload.getEmployeeId());
            HrAttendanceAppeal appeal = new HrAttendanceAppeal();
            appeal.setTenantId(tenantId());
            appeal.setAppealNo("ATA" + UUID.randomUUID().toString().replace("-", ""));
            appeal.setEmployeeId(employee.getId());
            appeal.setEmployeeName(employee.getName());
            appeal.setDeptId(employee.getDeptId());
            if (employee.getDeptId() != null) {
                appeal.setDeptName(orgDirectoryService.findDeptName(tenantId(), employee.getDeptId()));
            }
            appeal.setAttendanceRecordId(record.getId());
            appeal.setAttendanceDate(record.getAttendanceDate());
            appeal.setExceptionType(payload.getExceptionType());
            appeal.setReason(payload.getReason());
            appeal.setEvidenceUrls(payload.getEvidenceUrls());
            appeal.setExpectedCheckIn(payload.getExpectedCheckIn());
            appeal.setExpectedCheckOut(payload.getExpectedCheckOut());
            appeal.setStatus("APPROVING");
            appeal.setDeleted(0);
            appeal.setVersion(0);
            appeal.setCreateBy(userName());
            appeal.setUpdateBy(userName());
            LocalDateTime now = LocalDateTime.now();
            appeal.setCreateTime(now);
            appeal.setUpdateTime(now);
            appealMapper.insert(appeal);

            String processKey = runtimeSysConfigService.getString(
                    "sys.hr.attendance.appealProcessKey", "hr_attendance_appeal");
            Map<String, Object> variables = new LinkedHashMap<>();
            variables.put("appealId", appeal.getId());
            variables.put("appealNo", appeal.getAppealNo());
            variables.put("employeeId", employee.getId());
            variables.put("employeeName", employee.getName());
            variables.put("deptId", employee.getDeptId());
            variables.put("attendanceDate", record.getAttendanceDate().toString());
            variables.put("exceptionType", appeal.getExceptionType());
            variables.put("reason", appeal.getReason());
            String reservationToken = workflowBridgeService.submitApproval(
                    "HR_ATTENDANCE_APPEAL",
                    appeal.getId(),
                    appeal.getAppealNo(),
                    processKey,
                    "考勤异常申诉-" + employee.getName() + "(" + record.getAttendanceDate() + ")",
                    null,
                    variables);
            appeal.setInstanceId(reservationToken);
            appealMapper.updateById(appeal);

            support.audit("ATTENDANCE_APPEAL", appeal.getId(), "SUBMIT", Map.of("recordId", record.getId()));
            return appeal.getId();
        });
    }

    @Override
    public void managerReview(Long id, boolean pass, String remark) {
        throw new HrBusinessException("WORKFLOW_REQUIRED", "考勤申诉审批须经由工作流待办处理，禁止直接变更状态");
    }

    @Override
    public void hrReview(Long id, String finalDecision, String remark) {
        throw new HrBusinessException("WORKFLOW_REQUIRED", "考勤申诉审批须经由工作流待办处理，禁止直接变更状态");
    }

    @Override
    @Audit(name = "取消考勤申诉", highRisk = true)
    public void cancel(Long id) {
        support.locked("attendance-appeal:" + id, () -> {
            HrAttendanceAppeal appeal = get(id);
            essSupport.assertOwner(appeal.getEmployeeId());
            if ("CANCELLED".equals(appeal.getStatus())) {
                return null;
            }
            if (!List.of("DRAFT", "PENDING", "APPROVING").contains(appeal.getStatus())) {
                throw new HrBusinessException("INVALID_APPEAL_STATE", "当前状态不可撤回");
            }
            String instanceId = appeal.getInstanceId();
            appeal.setStatus("CANCELLED");
            update(appeal);
            if (StringUtils.hasText(instanceId)) {
                workflowBridgeService.cancelApproval("HR_ATTENDANCE_APPEAL", id, instanceId, "申请人撤回考勤申诉");
            }
            support.audit("ATTENDANCE_APPEAL", id, "CANCEL", Map.of());
            return null;
        });
    }

    @Override
    public HrAttendanceAppealVO getDetail(Long id) {
        return objectMapper.convertValue(get(id), HrAttendanceAppealVO.class);
    }

    private HrAttendanceAppeal get(Long id) {
        HrAttendanceAppeal appeal = id == null ? null : appealMapper.selectScopedById(tenantId(), id);
        if (appeal == null) {
            throw new HrBusinessException("APPEAL_NOT_FOUND", "考勤申诉不存在");
        }
        support.assertEmployeeScope(appeal.getEmployeeId());
        return appeal;
    }

    private void update(HrAttendanceAppeal appeal) {
        appeal.setUpdateBy(userName());
        appeal.setUpdateTime(LocalDateTime.now());
        if (appealMapper.updateById(appeal) != 1) {
            throw new HrBusinessException("APPEAL_CONFLICT", "申诉状态已变更，请刷新");
        }
    }
}
