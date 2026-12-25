package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.dto.HolidayCalendarDTO;
import com.cloudflow.auth.domain.dto.HolidayDateBatchDTO;
import com.cloudflow.auth.domain.vo.HolidayCalendarVO;
import com.cloudflow.auth.domain.vo.HolidayYearViewVO;
import com.cloudflow.auth.domain.vo.SysHolidayDateVO;
import com.cloudflow.auth.service.HolidayManagementService;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import jakarta.validation.Valid;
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

import java.time.LocalDate;
import java.util.List;

/**
 * 节假日日历管理（前端消费全年视图 year-view 单接口，内部查询走 HolidayInnerController）。
 */
@RestController
@RequestMapping({"/system/holidays", "/system/holiday"})
@RequiredArgsConstructor
public class SysHolidayController {
    private final HolidayManagementService service;

    @GetMapping({"/calendars", "/calendar/list"})
    @SaCheckPermission("system:holiday:list")
    public R<PageResult<HolidayCalendarVO>> calendarList(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return R.ok(service.listVO(pageNum, pageSize));
    }

    @GetMapping({"/calendars/{id}", "/calendar/{id}"})
    @SaCheckPermission("system:holiday:list")
    public R<HolidayCalendarVO> calendarInfo(@PathVariable("id") Long id) {
        return R.ok(service.getVO(id));
    }

    @GetMapping("/calendars/{id}/year-view")
    @SaCheckPermission("system:holiday:list")
    public R<HolidayYearViewVO> yearView(
            @PathVariable("id") Long id,
            @RequestParam(required = false) Integer year) {
        int resolvedYear = year == null ? LocalDate.now().getYear() : year;
        return R.ok(service.yearView(id, resolvedYear));
    }

    @SysLog("新增节假日日历")
    @RepeatSubmit
    @PostMapping({"/calendars", "/calendar"})
    @SaCheckPermission("system:holiday:add")
    public R<Void> addCalendar(@RequestBody @Valid HolidayCalendarDTO dto) {
        service.add(dto);
        return R.ok();
    }

    @SysLog("修改节假日日历")
    @PutMapping({"/calendars", "/calendar"})
    @SaCheckPermission("system:holiday:edit")
    public R<Void> editCalendar(@RequestBody @Valid HolidayCalendarDTO dto) {
        service.edit(dto);
        return R.ok();
    }

    @SysLog("删除节假日日历")
    @DeleteMapping({"/calendars/{ids}", "/calendar/{ids}"})
    @SaCheckPermission("system:holiday:remove")
    public R<Void> removeCalendar(@PathVariable("ids") List<Long> ids) {
        service.remove(ids);
        return R.ok();
    }

    @GetMapping({"/dates", "/date/list"})
    @SaCheckPermission("system:holiday:list")
    public R<List<SysHolidayDateVO>> dateList(@RequestParam("calendarId") Long calendarId,
                                              @RequestParam("yearNo") Integer yearNo) {
        return R.ok(service.dates(calendarId, yearNo));
    }

    @SysLog("批量保存节假日明细")
    @RepeatSubmit
    @PostMapping({"/dates/batch", "/date/batch"})
    @SaCheckPermission("system:holiday:edit")
    public R<Void> batchSave(@RequestBody @Valid HolidayDateBatchDTO dto) {
        service.batchSave(dto);
        return R.ok();
    }

    @SysLog("删除节假日明细")
    @DeleteMapping({"/dates/{ids}", "/date/{ids}"})
    @SaCheckPermission("system:holiday:remove")
    public R<Void> removeDates(@PathVariable("ids") List<Long> ids) {
        service.removeDates(ids);
        return R.ok();
    }
}
