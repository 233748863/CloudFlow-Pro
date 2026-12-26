package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaRiskAlert;
import com.cloudflow.oa.domain.SysVehicle;
import com.cloudflow.oa.domain.VehicleUsage;
import com.cloudflow.oa.domain.VehicleViolation;
import com.cloudflow.oa.domain.dto.VehicleDispatchDTO;
import com.cloudflow.oa.mapper.OaRiskAlertMapper;
import com.cloudflow.oa.mapper.SysVehicleMapper;
import com.cloudflow.oa.mapper.VehicleUsageMapper;
import com.cloudflow.oa.mapper.VehicleViolationMapper;
import com.cloudflow.oa.service.IVehicleUsageService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import com.cloudflow.oa.util.OaContractConstants;
import com.cloudflow.oa.util.VehicleConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class VehicleUsageServiceImpl extends ServiceImpl<VehicleUsageMapper, VehicleUsage> implements IVehicleUsageService {

    private final OaWorkflowBridgeService oaWorkflowBridgeService;
    private final VehicleUsageMapper usageMapper;
    private final SysVehicleMapper vehicleMapper;
    private final OaRiskAlertMapper riskAlertMapper;
    private final VehicleViolationMapper violationMapper;
    private final OaRemoteReferenceService remoteReferenceService;

    @Override
    public PageResult<VehicleUsage> queryPage(VehicleUsage usage, PageQuery pageQuery) {
        applyDataScope(usage);
        Page<VehicleUsage> page = (Page<VehicleUsage>) usageMapper.selectUsagePage(pageQuery.build(), usage);
        remoteReferenceService.hydrateVehicleUsages(UserContext.getTenantId(), page.getRecords());
        return PageResult.build(page);
    }

    private void applyDataScope(VehicleUsage usage) {
        Integer dsType = UserContext.getDsType();
        if (usage == null || dsType == null || dsType == 0 || isAdmin()) {
            return;
        }
        if (dsType == 4) {
            usage.setApplicantId(UserContext.getUserId());
            return;
        }
        List<Long> deptIds = UserContext.getDsDeptIds();
        List<Long> distinctDeptIds = deptIds == null ? List.of() : deptIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        usage.setVisibleDeptIds(distinctDeptIds);
        if (distinctDeptIds.isEmpty()) {
            usage.setVisibleApplicantIds(List.of());
            return;
        }
        List<Long> applicantIds = remoteReferenceService.listUsersByDepts(UserContext.getTenantId(), distinctDeptIds, true)
                .stream()
                .map(OaRemoteModels.UserOptionVO::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        usage.setVisibleApplicantIds(applicantIds);
    }

    private boolean isAdmin() {
        return UserContext.getRoles() != null
                && UserContext.getRoles().stream().anyMatch(role -> "admin".equalsIgnoreCase(role));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'vehicle:' + #usage.vehicleId + ':submit'")
    public R<Void> submitUsage(VehicleUsage usage) {
        long count = usageMapper.countConflictingUsages(
                usage.getVehicleId(),
                usage.getStartTime(),
                usage.getEndTime());
        if (count > 0L) {
            return R.fail("所选车辆在该时间段已被占用");
        }

        usage.setStatus(VehicleConstants.USAGE_STATUS_PENDING);
        usage.setDriverMode(usage.getDriverMode() == null ? 0 : usage.getDriverMode());
        this.save(usage);

        Map<String, Object> variables = new HashMap<>();
        variables.put("initiator", usage.getApplicantId());
        variables.put("vehicleId", usage.getVehicleId());
        variables.put("destination", usage.getDestination());
        variables.put("vehicleInfo", usage.getReason());
        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.VEHICLE_APPROVAL,
                usage.getUsageId(),
                "YC-" + usage.getUsageId(),
                "vehicle_approval",
                variables);
        usage.setProcessInstanceId(reservation);
        this.updateById(usage);
        return R.ok();
    }

    @Override
    public VehicleUsage getUsageDetail(Long usageId) {
        VehicleUsage detail = usageMapper.selectUsageDetail(usageId);
        remoteReferenceService.hydrateVehicleUsage(UserContext.getTenantId(), detail);
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'vehicle:usage:' + #usageId + ':dispatch'")
    public R<Void> dispatchVehicle(Long usageId, VehicleDispatchDTO dto) {
        VehicleUsage usage = getById(usageId);
        if (usage == null) {
            return R.fail("用车记录不存在");
        }
        if (!VehicleConstants.USAGE_STATUS_APPROVED.equals(usage.getStatus())) {
            return R.fail("当前状态不允许派车");
        }

        int driverMode = dto.getDriverMode() == null ? 0 : dto.getDriverMode();
        usage.setDriverMode(driverMode);
        usage.setDriverId(driverMode == 0 ? usage.getApplicantId() : dto.getDriverId());
        usage.setStartMileage(dto.getStartMileage());
        usage.setDispatchRemark(dto.getDispatchRemark());
        usage.setDispatchTime(LocalDateTime.now());
        usage.setActualStartTime(dto.getActualStartTime() == null ? LocalDateTime.now() : dto.getActualStartTime());
        usage.setStatus(VehicleConstants.USAGE_STATUS_IN_USE);
        updateById(usage);

        if (dto.getStartMileage() != null) {
            SysVehicle vehicle = vehicleMapper.selectById(usage.getVehicleId());
            if (vehicle != null) {
                vehicle.setMileage(dto.getStartMileage());
                vehicleMapper.updateById(vehicle);
            }
        }

        clearOpenRisk(usage.getVehicleId(), VehicleConstants.RISK_CODE_OVERDUE_RETURN);
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'vehicle:usage:' + #usageId + ':return'")
    public R<Void> returnVehicle(Long usageId, double endMileage, String remark, String returnLocation) {
        VehicleUsage usage = this.getById(usageId);
        if (usage == null) {
            return R.fail("用车记录不存在");
        }
        if (!VehicleConstants.USAGE_STATUS_IN_USE.equals(usage.getStatus())
                && !VehicleConstants.USAGE_STATUS_APPROVED.equals(usage.getStatus())) {
            return R.fail("当前状态不允许执行还车操作");
        }
        usage.setStatus(VehicleConstants.USAGE_STATUS_COMPLETED);
        usage.setEndMileage(BigDecimal.valueOf(endMileage));
        usage.setActualEndTime(LocalDateTime.now());
        usage.setReturnRemark(remark);
        if (returnLocation != null && !returnLocation.isBlank()) {
            usage.setReturnLocation(returnLocation);
        }
        this.updateById(usage);

        SysVehicle vehicle = vehicleMapper.selectById(usage.getVehicleId());
        if (vehicle != null) {
            vehicle.setMileage(BigDecimal.valueOf(endMileage));
            if (usage.getReturnLocation() != null && !usage.getReturnLocation().isBlank()) {
                vehicle.setLocation(usage.getReturnLocation());
            }
            vehicleMapper.updateById(vehicle);
        }

        clearOpenRisk(usage.getVehicleId(), VehicleConstants.RISK_CODE_OVERDUE_RETURN);
        scanVehicleRisks(usage.getVehicleId());
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "取消车辆使用申请", highRisk = true)
    public R<Void> cancelUsage(Long usageId) {
        VehicleUsage usage = this.getById(usageId);
        if (usage == null) {
            return R.fail("用车记录不存在");
        }
        if (!VehicleConstants.USAGE_STATUS_PENDING.equals(usage.getStatus())
                && !VehicleConstants.USAGE_STATUS_DRAFT.equals(usage.getStatus())) {
            return R.fail("只有草稿或审批中状态的申请才可以取消");
        }
        String instanceId = usage.getProcessInstanceId();
        usage.setStatus(VehicleConstants.USAGE_STATUS_CANCELLED);
        this.updateById(usage);
        oaWorkflowBridgeService.cancelWorkflow(
                OaBusinessTypes.VEHICLE_APPROVAL,
                usage.getUsageId(),
                instanceId,
                "申请人取消用车申请");
        return R.ok();
    }

    public void scanVehicleRisks(Long vehicleId) {
        if (vehicleId == null) {
            return;
        }
        SysVehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null) {
            return;
        }

        VehicleUsage currentUsage = usageMapper.selectCurrentUsageByVehicleId(vehicleId);
        remoteReferenceService.hydrateVehicleUsage(vehicle.getTenantId() != null ? vehicle.getTenantId() : UserContext.getTenantId(), currentUsage);
        if (currentUsage != null && currentUsage.getEndTime() != null
                && LocalDateTime.now().isAfter(currentUsage.getEndTime().plusMinutes(30))) {
            createOpenRisk(vehicle, currentUsage, VehicleConstants.RISK_CODE_OVERDUE_RETURN, "车辆逾期未归还", OaContractConstants.RISK_LEVEL_HIGH);
        }

        if (vehicle.getInsuranceExpiry() != null && withinThreshold(vehicle.getInsuranceExpiry(), 30)) {
            createOpenRisk(vehicle, currentUsage, VehicleConstants.RISK_CODE_INSURANCE_EXPIRY, "车辆保险即将到期", OaContractConstants.RISK_LEVEL_MEDIUM);
        }
        if (vehicle.getAnnualInspectionExpiry() != null && withinThreshold(vehicle.getAnnualInspectionExpiry(), 30)) {
            createOpenRisk(vehicle, currentUsage, VehicleConstants.RISK_CODE_INSPECTION_EXPIRY, "车辆年检即将到期", OaContractConstants.RISK_LEVEL_MEDIUM);
        }
        if (vehicle.getNextMaintenanceMileage() != null && vehicle.getMileage() != null
                && vehicle.getNextMaintenanceMileage().subtract(vehicle.getMileage()).compareTo(BigDecimal.valueOf(500)) <= 0) {
            createOpenRisk(vehicle, currentUsage, VehicleConstants.RISK_CODE_MAINTENANCE_DUE, "车辆接近保养里程", OaContractConstants.RISK_LEVEL_MEDIUM);
        }
        long pendingViolations = violationMapper.selectCount(new LambdaQueryWrapper<VehicleViolation>()
                .eq(VehicleViolation::getVehicleId, vehicleId)
                .in(VehicleViolation::getStatus, "PENDING", "PROCESSING"));
        if (pendingViolations > 0L) {
            createOpenRisk(vehicle, currentUsage, VehicleConstants.RISK_CODE_PENDING_VIOLATION, "车辆存在未处理违章", OaContractConstants.RISK_LEVEL_HIGH);
        }
    }

    private void createOpenRisk(SysVehicle vehicle, VehicleUsage currentUsage, String riskCode, String riskName, String riskLevel) {
        Long vehicleId = vehicle.getVehicleId();
        long exists = riskAlertMapper.countActiveByCode(VehicleConstants.BUSINESS_TYPE_VEHICLE, vehicleId, riskCode);
        if (exists > 0L) {
            return;
        }

        OaRiskAlert risk = new OaRiskAlert();
        risk.setBusinessType(VehicleConstants.BUSINESS_TYPE_VEHICLE);
        risk.setBusinessId(vehicleId);
        risk.setRiskCode(riskCode);
        risk.setRiskName(riskName);
        risk.setRiskLevel(riskLevel);
        risk.setRiskSource(OaContractConstants.RISK_SOURCE_RULE);
        risk.setRiskStatus(OaContractConstants.RISK_STATUS_OPEN);
        applyVehicleRiskOwner(risk, vehicle, currentUsage);
        risk.setDetectedTime(LocalDateTime.now());
        risk.setCreateTime(LocalDateTime.now());
        risk.setUpdateTime(LocalDateTime.now());
        riskAlertMapper.insert(risk);
    }

    private void applyVehicleRiskOwner(OaRiskAlert risk, SysVehicle vehicle, VehicleUsage currentUsage) {
        if (currentUsage != null && currentUsage.getDriverId() != null) {
            risk.setOwnerId(currentUsage.getDriverId());
            risk.setOwnerName(resolveName(currentUsage.getDriverName(), currentUsage.getDriverId()));
            return;
        }
        if (currentUsage != null && currentUsage.getApplicantId() != null) {
            risk.setOwnerId(currentUsage.getApplicantId());
            risk.setOwnerName(resolveName(currentUsage.getApplicantName(), currentUsage.getApplicantId()));
            return;
        }
        if (vehicle != null && vehicle.getManagerUserId() != null) {
            risk.setOwnerId(vehicle.getManagerUserId());
            risk.setOwnerName(resolveName(null, vehicle.getManagerUserId()));
        }
    }

    private String resolveName(String name, Long userId) {
        if (StringUtils.hasText(name)) {
            return name;
        }
        return userId == null ? null : "用户" + userId;
    }

    private void clearOpenRisk(Long vehicleId, String riskCode) {
        OaRiskAlert risk = riskAlertMapper.selectLatestActiveByCode(VehicleConstants.BUSINESS_TYPE_VEHICLE, vehicleId, riskCode);
        if (risk != null) {
            risk.setRiskStatus(OaContractConstants.RISK_STATUS_CLOSED);
            risk.setHandledTime(LocalDateTime.now());
            risk.setUpdateTime(LocalDateTime.now());
            riskAlertMapper.updateById(risk);
        }
    }

    private boolean withinThreshold(LocalDateTime target, int days) {
        LocalDateTime now = LocalDateTime.now();
        return !target.isBefore(now) && !target.isAfter(now.plusDays(days));
    }
}
