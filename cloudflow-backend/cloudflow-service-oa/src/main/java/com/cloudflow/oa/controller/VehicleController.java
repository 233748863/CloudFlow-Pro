package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.SysVehicle;
import com.cloudflow.oa.domain.VehicleExpense;
import com.cloudflow.oa.domain.VehicleFuelLog;
import com.cloudflow.oa.domain.VehicleMaintenance;
import com.cloudflow.oa.domain.VehicleUsage;
import com.cloudflow.oa.domain.VehicleViolation;
import com.cloudflow.oa.domain.dto.VehicleDispatchDTO;
import com.cloudflow.oa.domain.dto.VehicleExpenseRequest;
import com.cloudflow.oa.domain.dto.VehicleFuelLogRequest;
import com.cloudflow.oa.domain.dto.VehicleMaintenanceRequest;
import com.cloudflow.oa.domain.dto.VehicleRequest;
import com.cloudflow.oa.domain.dto.VehicleReturnDTO;
import com.cloudflow.oa.domain.dto.VehicleUsageRequest;
import com.cloudflow.oa.domain.dto.VehicleViolationRequest;
import com.cloudflow.oa.domain.vo.VehicleExpenseStatsVO;
import com.cloudflow.oa.domain.vo.VehicleExpenseVO;
import com.cloudflow.oa.domain.vo.VehicleFuelLogVO;
import com.cloudflow.oa.domain.vo.VehicleFuelStatsVO;
import com.cloudflow.oa.domain.vo.VehicleMaintenanceVO;
import com.cloudflow.oa.domain.vo.VehicleProfileVO;
import com.cloudflow.oa.domain.vo.VehicleScheduleItemVO;
import com.cloudflow.oa.domain.vo.VehicleStatsVO;
import com.cloudflow.oa.domain.vo.VehicleUsageVO;
import com.cloudflow.oa.domain.vo.VehicleVO;
import com.cloudflow.oa.domain.vo.VehicleViolationVO;
import com.cloudflow.oa.service.IVehicleExpenseService;
import com.cloudflow.oa.service.IVehicleFuelLogService;
import com.cloudflow.oa.service.IVehicleMaintenanceService;
import com.cloudflow.oa.service.IVehicleService;
import com.cloudflow.oa.service.IVehicleUsageService;
import com.cloudflow.oa.service.IVehicleViolationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

/**
 * 车辆管理 Controller
 */
@RestController
@RequestMapping("/vehicle")
@RequiredArgsConstructor
public class VehicleController {

    private final IVehicleService vehicleService;
    private final IVehicleUsageService vehicleUsageService;
    private final IVehicleExpenseService vehicleExpenseService;
    private final IVehicleMaintenanceService vehicleMaintenanceService;
    private final IVehicleViolationService vehicleViolationService;
    private final IVehicleFuelLogService vehicleFuelLogService;

    // ==================== 车辆管理 ====================

    @GetMapping("/list")
    @SaCheckPermission("oa:vehicle:list")
    public R<PageResult<VehicleVO>> list(VehicleRequest vehicle, PageQuery pageQuery) {
        SysVehicle query = vehicle == null ? new SysVehicle() : vehicle.toEntity();
        return R.ok(mapPageResult(vehicleService.queryPage(query, pageQuery), VehicleVO::from));
    }

    @GetMapping("/available")
    @SaCheckPermission("oa:vehicle:list")
    public R<List<VehicleVO>> listAvailable() {
        return R.ok(vehicleService.listAvailable().stream().map(VehicleVO::from).toList());
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:vehicle:list")
    public R<VehicleVO> getInfo(@PathVariable("id") Long id) {
        return R.ok(VehicleVO.from(vehicleService.getById(id)));
    }

    @GetMapping("/{id}/profile")
    @SaCheckPermission("oa:vehicle:list")
    public R<VehicleProfileVO> getProfile(@PathVariable("id") Long id) {
        return R.ok(vehicleService.getVehicleProfile(id));
    }

    @GetMapping("/schedule")
    @SaCheckPermission("oa:vehicle:list")
    public R<List<VehicleScheduleItemVO>> getSchedule(@RequestParam(value = "vehicleId", required = false) Long vehicleId,
                                                      @RequestParam(value = "startDate", required = false) LocalDateTime startDate,
                                                      @RequestParam(value = "endDate", required = false) LocalDateTime endDate) {
        return R.ok(vehicleService.getVehicleSchedule(vehicleId, startDate, endDate));
    }

    @SysLog("新增车辆")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("oa:vehicle:add")
    public R<Void> add(@RequestBody VehicleRequest request) {
        return R.result(vehicleService.save(request.toEntity()));
    }

    @SysLog("编辑车辆")
    @PutMapping
    @SaCheckPermission("oa:vehicle:edit")
    public R<Void> edit(@RequestBody VehicleRequest request) {
        return R.result(vehicleService.updateById(request.toEntity()));
    }

    @SysLog("删除车辆")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("oa:vehicle:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        return R.result(vehicleService.removeBatchByIds(ids));
    }

    @GetMapping("/stats")
    @SaCheckPermission("oa:vehicle:list")
    public R<VehicleStatsVO> getVehicleStats() {
        return R.ok(vehicleService.getVehicleStats());
    }

    // ==================== 用车申请 ====================

    @GetMapping("/usage/list")
    @SaCheckPermission("oa:vehicle:usage")
    public R<PageResult<VehicleUsageVO>> listUsage(VehicleUsageRequest usage, PageQuery pageQuery) {
        VehicleUsage query = usage == null ? new VehicleUsage() : usage.toEntity();
        return R.ok(mapPageResult(vehicleUsageService.queryPage(query, pageQuery), VehicleUsageVO::from));
    }

    @SysLog("提交用车申请")
    @RepeatSubmit
    @PostMapping("/usage")
    @SaCheckPermission("oa:vehicle:booking")
    public R<Void> submitUsage(@RequestBody VehicleUsageRequest request) {
        return vehicleUsageService.submitUsage(request.toEntity());
    }

    @GetMapping("/usage/{id}")
    @SaCheckPermission("oa:vehicle:usage")
    public R<VehicleUsageVO> getUsageInfo(@PathVariable("id") Long id) {
        return R.ok(VehicleUsageVO.from(vehicleUsageService.getUsageDetail(id)));
    }

    @SysLog("派车")
    @PutMapping("/usage/{id}/dispatch")
    @SaCheckPermission("oa:vehicle:dispatch")
    public R<Void> dispatchUsage(@PathVariable("id") Long id, @RequestBody VehicleDispatchDTO dto) {
        return vehicleUsageService.dispatchVehicle(id, dto);
    }

    @SysLog("归还车辆")
    @PutMapping("/usage/{id}/return")
    @SaCheckPermission("oa:vehicle:return")
    public R<Void> returnVehicle(@PathVariable("id") Long id, @RequestBody VehicleReturnDTO dto) {
        String remark = dto.getRemark() == null ? "" : dto.getRemark();
        return vehicleUsageService.returnVehicle(id, dto.getEndMileage(), remark, dto.getReturnLocation());
    }

    @SysLog("取消用车申请")
    @PutMapping("/usage/{id}/cancel")
    @SaCheckPermission("oa:vehicle:cancel")
    public R<Void> cancelUsage(@PathVariable("id") Long id) {
        return vehicleUsageService.cancelUsage(id);
    }

    // ==================== 费用管理 ====================

    @GetMapping("/expense/list")
    @SaCheckPermission("oa:vehicle:usage")
    public R<PageResult<VehicleExpenseVO>> listExpense(VehicleExpenseRequest expense,
                                                       PageQuery pageQuery,
                                                       @RequestParam(value = "startDate", required = false) String startDate,
                                                       @RequestParam(value = "endDate", required = false) String endDate) {
        VehicleExpense query = expense == null ? new VehicleExpense() : expense.toEntity();
        return R.ok(mapPageResult(vehicleExpenseService.queryPage(query, pageQuery, startDate, endDate), VehicleExpenseVO::from));
    }

    @SysLog("新增车辆费用")
    @RepeatSubmit
    @PostMapping("/expense")
    @SaCheckPermission("oa:vehicle:expense:add")
    public R<Void> addExpense(@RequestBody VehicleExpenseRequest request) {
        return R.result(vehicleExpenseService.save(request.toEntity()));
    }

    @GetMapping("/expense/stats")
    @SaCheckPermission("oa:vehicle:usage")
    public R<VehicleExpenseStatsVO> getExpenseStats(@RequestParam(value = "startDate", required = false) String startDate,
                                                    @RequestParam(value = "endDate", required = false) String endDate) {
        return R.ok(vehicleExpenseService.getExpenseStats(startDate, endDate));
    }

    @GetMapping("/maintenance/list")
    @SaCheckPermission("oa:vehicle:list")
    public R<PageResult<VehicleMaintenanceVO>> listMaintenance(VehicleMaintenanceRequest maintenance, PageQuery pageQuery) {
        VehicleMaintenance query = maintenance == null ? new VehicleMaintenance() : maintenance.toEntity();
        return R.ok(mapPageResult(vehicleMaintenanceService.queryPage(query, pageQuery), VehicleMaintenanceVO::from));
    }

    @SysLog("新增车辆维保")
    @RepeatSubmit
    @PostMapping("/maintenance")
    @SaCheckPermission("oa:vehicle:maintenance:add")
    public R<Void> addMaintenance(@RequestBody VehicleMaintenanceRequest request) {
        return R.result(vehicleMaintenanceService.save(request.toEntity()));
    }

    @GetMapping("/violation/list")
    @SaCheckPermission("oa:vehicle:list")
    public R<PageResult<VehicleViolationVO>> listViolation(VehicleViolationRequest violation, PageQuery pageQuery) {
        VehicleViolation query = violation == null ? new VehicleViolation() : violation.toEntity();
        return R.ok(mapPageResult(vehicleViolationService.queryPage(query, pageQuery), VehicleViolationVO::from));
    }

    @SysLog("新增车辆违章")
    @RepeatSubmit
    @PostMapping("/violation")
    @SaCheckPermission("oa:vehicle:violation:add")
    public R<Void> addViolation(@RequestBody VehicleViolationRequest request) {
        return R.result(vehicleViolationService.save(request.toEntity()));
    }

    // ==================== 油耗记录 ====================

    @GetMapping("/fuel/list")
    @SaCheckPermission("oa:vehicle:list")
    public R<Page<VehicleFuelLogVO>> listFuelLog(
            @RequestParam(value = "vehicleId", required = false) Long vehicleId,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        Page<VehicleFuelLog> page = vehicleFuelLogService.queryPage(vehicleId, startDate, endDate, pageNum, pageSize);
        Page<VehicleFuelLogVO> target = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        target.setRecords(page.getRecords().stream().map(VehicleFuelLogVO::from).toList());
        return R.ok(target);
    }

    @SysLog("新增车辆油耗记录")
    @RepeatSubmit
    @PostMapping("/fuel")
    @SaCheckPermission("oa:vehicle:expense:add")
    public R<Void> addFuelLog(@RequestBody VehicleFuelLogRequest request) {
        return R.result(vehicleFuelLogService.saveFuelLog(request.toEntity()));
    }

    @SysLog("修改车辆油耗记录")
    @PutMapping("/fuel")
    @SaCheckPermission("oa:vehicle:expense:add")
    public R<Void> updateFuelLog(@RequestBody VehicleFuelLogRequest request) {
        return R.result(vehicleFuelLogService.updateFuelLog(request.toEntity()));
    }

    @SysLog("删除车辆油耗记录")
    @DeleteMapping("/fuel/{id}")
    @SaCheckPermission("oa:vehicle:expense:add")
    public R<Void> removeFuelLog(@PathVariable("id") Long id) {
        return R.result(vehicleFuelLogService.removeById(id));
    }

    @GetMapping("/fuel/stats")
    @SaCheckPermission("oa:vehicle:list")
    public R<VehicleFuelStatsVO> fuelStats(@RequestParam("vehicleId") Long vehicleId,
                                           @RequestParam(value = "recentDays", required = false) Integer recentDays) {
        return R.ok(vehicleFuelLogService.statsByVehicle(vehicleId, recentDays));
    }

    private <S, T> PageResult<T> mapPageResult(PageResult<S> source, Function<S, T> mapper) {
        if (source == null) {
            return new PageResult<>(List.of(), 0L, 1, 10);
        }
        List<T> items = source.getItems() == null
                ? List.of()
                : source.getItems().stream().map(mapper).toList();
        return new PageResult<>(items, source.getTotal(), source.getPageNum(), source.getPageSize());
    }
}
