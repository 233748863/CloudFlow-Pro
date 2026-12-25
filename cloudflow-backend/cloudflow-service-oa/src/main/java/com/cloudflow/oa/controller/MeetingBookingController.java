package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.message.api.MessageChannelReadiness;
import com.cloudflow.oa.domain.MeetingRoom;
import com.cloudflow.oa.domain.OaMeetingMinutes;
import com.cloudflow.oa.domain.SysScheduleEvent;
import com.cloudflow.oa.domain.dto.MeetingAttendanceRequest;
import com.cloudflow.oa.domain.dto.MeetingCommands;
import com.cloudflow.oa.domain.dto.MeetingMinutesRequest;
import com.cloudflow.oa.domain.dto.OaMeetingDecision;
import com.cloudflow.oa.domain.vo.MeetingAttendanceVO;
import com.cloudflow.oa.domain.vo.MeetingMinutesVO;
import com.cloudflow.oa.domain.vo.MeetingRoomVO;
import com.cloudflow.oa.domain.vo.MeetingViews;
import com.cloudflow.oa.domain.vo.ScheduleEventVO;
import com.cloudflow.oa.service.IOaMeetingMinutesService;
import com.cloudflow.oa.service.impl.OaMeetingBookingService;
import com.cloudflow.oa.service.impl.OaMeetingParticipantService;
import com.cloudflow.oa.service.impl.OaMeetingQueryService;
import com.cloudflow.oa.service.impl.OaMeetingReminderService;
import com.cloudflow.oa.service.impl.OaMeetingSeriesService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会议预约、周期会议与会议纪要统一控制器
 */
@RestController
@RequestMapping("/meeting")
@RequiredArgsConstructor
public class MeetingBookingController {

    private final OaMeetingBookingService bookings;
    private final OaMeetingQueryService queries;
    private final OaMeetingParticipantService participants;
    private final OaMeetingReminderService reminders;
    private final OaMeetingSeriesService series;
    private final IOaMeetingMinutesService minutesService;

    // ==================== 会议预约与看板 ====================

    @GetMapping("/email-readiness")
    @SaCheckPermission(value = {"oa:meeting:board", "oa:meeting:mine"}, mode = SaMode.OR)
    public R<MessageChannelReadiness> emailReadiness() {
        return R.ok(reminders.emailReadiness());
    }

    @GetMapping("/booking/{id}/delivery")
    @SaCheckPermission(value = {"oa:meeting:board", "oa:meeting:mine"}, mode = SaMode.OR)
    public R<List<OaMeetingReminderService.Delivery>> delivery(@PathVariable("id") Long id) {
        return R.ok(reminders.details(id));
    }

    @GetMapping("/participant-busy")
    @SaCheckPermission(value = {"oa:meeting:book", "oa:meeting:edit-own", "oa:meeting:series"}, mode = SaMode.OR)
    public R<MeetingViews.ParticipantConflicts> participantBusy(@RequestParam("userIds") List<Long> userIds,
            @RequestParam("start") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime end,
            @RequestParam(value = "excludeId", required = false) Long excludeId) {
        return R.ok(participants.query(userIds, start, end, excludeId));
    }

    @GetMapping("/board")
    @SaCheckPermission("oa:meeting:board")
    public R<PageResult<MeetingViews.RoomLane>> board(
            @RequestParam("start") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime end,
            @RequestParam(value = "capacity", required = false) Integer capacity,
            @RequestParam(value = "equipment", required = false) List<String> tags,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "50") int pageSize) {
        return R.ok(queries.board(start, end, capacity, tags, pageNum, pageSize));
    }

    @GetMapping("/room/available")
    @SaCheckPermission("oa:meeting:board")
    public R<PageResult<MeetingRoomVO>> available(
            @RequestParam("start") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime end,
            @RequestParam(value = "capacity", defaultValue = "1") int capacity,
            @RequestParam(value = "equipment", required = false) List<String> tags,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "50") int pageSize) {
        PageResult<MeetingRoom> page = queries.available(start, end, capacity, tags, pageNum, pageSize);
        List<MeetingRoomVO> items = page.getItems().stream().map(MeetingRoomVO::from).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/mine")
    @SaCheckPermission("oa:meeting:mine")
    public R<PageResult<ScheduleEventVO>> mine(
            @RequestParam("start") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime end,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        PageResult<SysScheduleEvent> page = queries.mine(start, end, pageNum, pageSize);
        List<ScheduleEventVO> items = page.getItems().stream().map(ScheduleEventVO::from).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/booking/{id}")
    @SaCheckPermission(value = {"oa:meeting:board", "oa:meeting:mine"}, mode = SaMode.OR)
    public R<MeetingViews.Detail> detail(@PathVariable("id") Long id) {
        return R.ok(queries.detail(id));
    }

    @PostMapping("/booking")
    @SaCheckPermission("oa:meeting:book")
    @RepeatSubmit
    @SysLog("创建本人会议预约")
    public R<ScheduleEventVO> create(@RequestBody MeetingCommands.Booking command) {
        return R.ok(ScheduleEventVO.from(bookings.create(command)));
    }

    @PutMapping("/booking/{id}")
    @SaCheckPermission("oa:meeting:edit-own")
    @RepeatSubmit
    @SysLog("修改本人会议预约")
    public R<ScheduleEventVO> update(@PathVariable("id") Long id, @RequestBody MeetingCommands.Booking command) {
        return R.ok(ScheduleEventVO.from(bookings.update(id, command)));
    }

    @PostMapping("/booking/{id}/submit")
    @SaCheckPermission("oa:meeting:book")
    @RepeatSubmit
    @SysLog("提交本人会议预约")
    public R<ScheduleEventVO> submit(@PathVariable("id") Long id, @RequestBody MeetingCommands.Submit command) {
        return R.ok(ScheduleEventVO.from(bookings.submit(id, command.version(), command.confirmParticipantConflicts())));
    }

    @PostMapping("/booking/{id}/cancel")
    @SaCheckPermission("oa:meeting:cancel-own")
    @RepeatSubmit
    @SysLog("取消本人会议预约")
    public R<ScheduleEventVO> cancel(@PathVariable("id") Long id, @RequestBody MeetingCommands.Change command) {
        return R.ok(ScheduleEventVO.from(bookings.cancel(id, command)));
    }

    @PostMapping("/booking/{id}/respond")
    @SaCheckPermission("oa:meeting:respond")
    @RepeatSubmit
    @SysLog("回应本人会议邀请")
    public R<MeetingAttendanceVO> respond(@PathVariable("id") Long id, @RequestBody MeetingCommands.Response command) {
        return R.ok(MeetingAttendanceVO.from(bookings.respond(id, command)));
    }

    @PostMapping("/booking/{id}/state")
    @SaCheckPermission(value = {"oa:meeting:edit-own", "oa:meeting:manage"}, mode = SaMode.OR)
    @RepeatSubmit
    @SysLog("更新会议实际状态")
    public R<ScheduleEventVO> state(@PathVariable("id") Long id, @RequestBody MeetingCommands.Change command) {
        return R.ok(ScheduleEventVO.from(bookings.state(id, command)));
    }

    @GetMapping("/usage")
    @SaCheckPermission("oa:meeting:usage")
    public R<PageResult<MeetingViews.Usage>> usage(
            @RequestParam("start") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime end,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "50") int pageSize) {
        return R.ok(queries.usage(start, end, pageNum, pageSize));
    }

    // ==================== 周期会议 ====================

    @PostMapping("/series/preview")
    @SaCheckPermission("oa:meeting:series")
    @RepeatSubmit.Disabled
    public R<MeetingViews.SeriesPreview> previewSeries(@RequestParam(value = "id", required = false) Long id,
            @RequestBody MeetingCommands.Booking command) {
        return R.ok(series.preview(id, command));
    }

    @PostMapping("/series")
    @SaCheckPermission("oa:meeting:series")
    @RepeatSubmit
    @SysLog("创建本人周期会议")
    public R<MeetingViews.SeriesResult> createSeries(@RequestBody MeetingCommands.Booking command) {
        return R.ok(series.create(command));
    }

    @PutMapping("/series/{id}")
    @SaCheckPermission("oa:meeting:series")
    @RepeatSubmit
    @SysLog("修改本人周期会议")
    public R<MeetingViews.SeriesResult> updateSeries(@PathVariable("id") Long id, @RequestBody MeetingCommands.Booking command) {
        return R.ok(series.update(id, command));
    }

    // ==================== 会议纪要与出席 ====================

    @GetMapping("/minutes/page")
    @SaCheckPermission("oa:meeting:list")
    public R<PageResult<MeetingMinutesVO>> minutesPage(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long scheduleEventId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<OaMeetingMinutes> page = minutesService.page(keyword, status, scheduleEventId, pageNum, pageSize);
        List<MeetingMinutesVO> items = page.getRecords().stream().map(MeetingMinutesVO::from).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @GetMapping("/minutes/{id}")
    @SaCheckPermission("oa:meeting:list")
    public R<MeetingMinutesVO> minutesDetail(@PathVariable Long id) {
        return R.ok(MeetingMinutesVO.from(minutesService.getDetail(id)));
    }

    @SysLog("新增会议纪要")
    @RepeatSubmit
    @PostMapping("/minutes")
    @SaCheckPermission("oa:meeting:edit")
    public R<Void> addMinutes(@RequestBody MeetingMinutesRequest request) {
        return minutesService.save(request.toEntity()) ? R.ok() : R.fail("新增失败");
    }

    @SysLog("修改会议纪要")
    @RepeatSubmit
    @PutMapping("/minutes")
    @SaCheckPermission("oa:meeting:edit")
    public R<Void> editMinutes(@RequestBody MeetingMinutesRequest request) {
        return minutesService.update(request.toEntity()) ? R.ok() : R.fail("更新失败");
    }

    @SysLog("删除会议纪要")
    @DeleteMapping("/minutes/{id}")
    @SaCheckPermission("oa:meeting:edit")
    public R<Void> removeMinutes(@PathVariable Long id) {
        return minutesService.remove(id) ? R.ok() : R.fail("删除失败");
    }

    @SysLog("确认会议纪要")
    @RepeatSubmit
    @PostMapping("/minutes/{id}/confirm")
    @SaCheckPermission("oa:meeting:edit")
    public R<Void> confirmMinutes(@PathVariable Long id) {
        return minutesService.confirm(id) ? R.ok() : R.fail("操作失败");
    }

    @GetMapping("/minutes/{id}/attendance")
    @SaCheckPermission("oa:meeting:list")
    public R<List<MeetingAttendanceVO>> listAttendance(@PathVariable Long id) {
        return R.ok(minutesService.listAttendance(id).stream().map(MeetingAttendanceVO::from).toList());
    }

    @SysLog("登记会议出席")
    @RepeatSubmit
    @PostMapping("/minutes/attendance")
    @SaCheckPermission("oa:meeting:edit")
    public R<Void> upsertAttendance(@RequestBody MeetingAttendanceRequest request) {
        return minutesService.upsertAttendance(request.toEntity()) ? R.ok() : R.fail("操作失败");
    }

    @SysLog("删除会议出席")
    @DeleteMapping("/minutes/attendance/{id}")
    @SaCheckPermission("oa:meeting:edit")
    public R<Void> removeAttendance(@PathVariable Long id) {
        return minutesService.removeAttendance(id) ? R.ok() : R.fail("删除失败");
    }

    @SysLog("会议决议项一键派发为工作任务")
    @RepeatSubmit
    @PostMapping("/minutes/{id}/dispatch-decisions")
    @SaCheckPermission("oa:meeting:edit")
    public R<List<Long>> dispatchDecisions(@PathVariable Long id,
            @RequestBody(required = false) List<OaMeetingDecision> decisions) {
        return R.ok(minutesService.dispatchDecisionsToWorkTasks(id, decisions));
    }
}
