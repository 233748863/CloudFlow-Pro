package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.DutySchedule;
import com.cloudflow.oa.domain.dto.DutyScheduleRequest;
import com.cloudflow.oa.domain.dto.DutySwapDTO;
import com.cloudflow.oa.domain.vo.DutyScheduleVO;
import com.cloudflow.oa.service.IDutyScheduleService;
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

import java.util.List;

/**
 * 值班排班 Controller
 */
@RestController
@RequestMapping("/duty")
@RequiredArgsConstructor
public class DutyScheduleController {

    private final IDutyScheduleService dutyScheduleService;

    @GetMapping("/list")
    @SaCheckPermission("oa:duty:list")
    public R<Page<DutyScheduleVO>> list(DutyScheduleRequest query,
                                        @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                        @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        DutySchedule entity = query == null ? new DutySchedule() : query.toEntity();
        IPage<DutySchedule> page = dutyScheduleService.queryPage(entity, pageNum, pageSize);
        Page<DutyScheduleVO> target = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        target.setRecords(page.getRecords().stream().map(DutyScheduleVO::from).toList());
        return R.ok(target);
    }

    @GetMapping("/calendar")
    @SaCheckPermission("oa:duty:list")
    public R<List<DutyScheduleVO>> calendar(@RequestParam("year") int year,
                                            @RequestParam("month") int month,
                                            @RequestParam(value = "deptId", required = false) Long deptId) {
        List<DutySchedule> list = dutyScheduleService.listByMonth(year, month, deptId);
        return R.ok(list.stream().map(DutyScheduleVO::from).toList());
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:duty:list")
    public R<DutyScheduleVO> getInfo(@PathVariable("id") Long id) {
        DutySchedule schedule = dutyScheduleService.getById(id);
        return schedule != null ? R.ok(DutyScheduleVO.from(schedule)) : R.fail("值班排班不存在");
    }

    @SysLog("新增值班排班")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("oa:duty:add")
    public R<Void> add(@RequestBody DutyScheduleRequest request) {
        DutySchedule schedule = request.toEntity();
        schedule.setCreateBy(UserContext.getUserName());
        schedule.setStatus("SCHEDULED");
        return R.result(dutyScheduleService.save(schedule));
    }

    @SysLog("批量新增值班排班")
    @RepeatSubmit
    @PostMapping("/batch")
    @SaCheckPermission("oa:duty:add")
    public R<Void> addBatch(@RequestBody List<DutyScheduleRequest> requests) {
        String currentUser = UserContext.getUserName();
        List<DutySchedule> schedules = requests.stream().map(req -> {
            DutySchedule schedule = req.toEntity();
            schedule.setCreateBy(currentUser);
            schedule.setStatus("SCHEDULED");
            return schedule;
        }).toList();
        return R.result(dutyScheduleService.saveBatch(schedules));
    }

    @SysLog("修改值班排班")
    @PutMapping
    @SaCheckPermission("oa:duty:edit")
    public R<Void> edit(@RequestBody DutyScheduleRequest request) {
        if (request == null || request.getScheduleId() == null) {
            return R.fail("排班ID不能为空");
        }
        return R.result(dutyScheduleService.updateById(request.toEntity()));
    }

    @SysLog("删除值班排班")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("oa:duty:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        return R.result(dutyScheduleService.removeBatchByIds(ids));
    }

    @SysLog("值班签到")
    @PutMapping("/checkin/{id}")
    @SaCheckPermission("oa:duty:checkin")
    public R<Void> checkIn(@PathVariable("id") Long id) {
        return R.result(dutyScheduleService.checkIn(id));
    }

    @SysLog("值班签退")
    @PutMapping("/checkout/{id}")
    @SaCheckPermission("oa:duty:checkout")
    public R<Void> checkOut(@PathVariable("id") Long id) {
        return R.result(dutyScheduleService.checkOut(id));
    }

    @SysLog("换班申请")
    @PutMapping("/swap/{id}")
    @SaCheckPermission("oa:duty:swap")
    public R<Void> swap(@PathVariable("id") Long id, @RequestBody DutySwapDTO dto) {
        return R.result(dutyScheduleService.swapDuty(id, dto.getBackupUserId(), dto.getBackupUserName(), dto.getReason()));
    }
}
