package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.SysScheduleEvent;
import com.cloudflow.oa.domain.dto.ScheduleEventRequest;
import com.cloudflow.oa.domain.dto.SyncDeviceRegisterDTO;
import com.cloudflow.oa.domain.dto.SyncDownloadDTO;
import com.cloudflow.oa.domain.dto.SyncResultDTO;
import com.cloudflow.oa.domain.dto.SyncUploadDTO;
import com.cloudflow.oa.domain.vo.ScheduleEventVO;
import com.cloudflow.oa.service.ISysScheduleService;
import com.cloudflow.oa.service.ISyncService;
import com.cloudflow.oa.service.impl.OaScheduleAttendeeEnricher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 个人日程与日历同步统一控制器（已彻底移除旧会议室预订/统计遗留接口）
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ScheduleController {

    private final ISysScheduleService sysScheduleService;
    private final ISyncService syncService;
    private final OaScheduleAttendeeEnricher scheduleAttendeeEnricher;

    @GetMapping("/schedule/my-events")
    @SaCheckPermission("oa:schedule:list")
    public R<List<ScheduleEventVO>> getMyEvents(@RequestParam(value = "start", required = false) String start,
            @RequestParam(value = "end", required = false) String end) {
        List<SysScheduleEvent> events = sysScheduleService.getMyEvents(UserContext.getUserId(), start, end);
        List<ScheduleEventVO> result = events.stream().map(ScheduleEventVO::from).toList();
        scheduleAttendeeEnricher.enrich(result);
        return R.ok(result);
    }

    @GetMapping("/schedule/today")
    @SaCheckPermission("oa:schedule:list")
    public R<List<ScheduleEventVO>> getTodaySchedule() {
        String today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE);
        List<SysScheduleEvent> events = sysScheduleService.getMyEvents(UserContext.getUserId(), today, today);
        List<ScheduleEventVO> result = events.stream().map(ScheduleEventVO::from).toList();
        scheduleAttendeeEnricher.enrich(result);
        return R.ok(result);
    }

    @SysLog("新增日程")
    @RepeatSubmit
    @PostMapping("/schedule")
    @SaCheckPermission("oa:schedule:add")
    public R<Boolean> add(@RequestBody ScheduleEventRequest request) {
        SysScheduleEvent event = request.toEntity();
        event.setCreatorId(UserContext.getUserId());
        return R.ok(sysScheduleService.createEvent(event));
    }

    @SysLog("编辑日程")
    @RepeatSubmit
    @PutMapping("/schedule")
    @SaCheckPermission("oa:schedule:edit")
    public R<Boolean> edit(@RequestBody ScheduleEventRequest request) {
        Long currentUserId = UserContext.getUserId();
        SysScheduleEvent existing = sysScheduleService.getById(request.getEventId());
        if (existing == null) {
            return R.fail("日程不存在");
        }
        if (!currentUserId.equals(existing.getCreatorId())) {
            return R.fail("无权编辑此日程，只有创建者可以编辑");
        }
        return R.ok(sysScheduleService.updateEvent(request.toEntity()));
    }

    @SysLog("删除日程")
    @RepeatSubmit
    @DeleteMapping("/schedule/{id}")
    @SaCheckPermission("oa:schedule:remove")
    public R<Boolean> remove(@PathVariable("id") Long id, @RequestParam("version") Integer version,
            @RequestParam("reason") String reason) {
        Long currentUserId = UserContext.getUserId();
        SysScheduleEvent existing = sysScheduleService.getById(id);
        if (existing == null) {
            return R.fail("日程不存在");
        }
        if (!currentUserId.equals(existing.getCreatorId())) {
            return R.fail("无权删除此日程，只有创建者可以删除");
        }
        return R.ok(sysScheduleService.cancelBooking(id, currentUserId, version, reason));
    }

    @SysLog("取消日程")
    @RepeatSubmit
    @PutMapping("/schedule/cancel/{id}")
    @SaCheckPermission("oa:schedule:cancel")
    public R<Boolean> cancelBooking(@PathVariable("id") Long id, @RequestParam("version") Integer version,
            @RequestParam("reason") String reason) {
        return R.ok(sysScheduleService.cancelBooking(id, UserContext.getUserId(), version, reason));
    }

    // ==================== 离线同步 ====================

    @PostMapping("/sync/register-device")
    @SaCheckPermission("oa:sync:register")
    @RepeatSubmit.Disabled
    public R<Void> registerDevice(@RequestBody SyncDeviceRegisterDTO registerDTO) {
        try {
            syncService.registerDevice(registerDTO);
            return R.ok();
        } catch (Exception e) {
            log.error("同步设备注册失败", e);
            return R.fail("设备注册失败: " + e.getMessage());
        }
    }

    @PostMapping("/sync/upload")
    @SaCheckPermission("oa:sync:upload")
    @RepeatSubmit.Disabled
    public R<SyncResultDTO> uploadOfflineData(@RequestBody SyncUploadDTO uploadDTO) {
        try {
            return R.ok(syncService.uploadOfflineData(uploadDTO));
        } catch (Exception e) {
            log.error("离线数据上传失败", e);
            return R.fail("数据上传失败: " + e.getMessage());
        }
    }

    @GetMapping("/sync/download")
    @SaCheckPermission("oa:sync:download")
    public R<SyncDownloadDTO> downloadIncrementalData(
            @RequestParam("lastSyncTime") Long lastSyncTime,
            @RequestParam("deviceId") String deviceId) {
        try {
            return R.ok(syncService.downloadIncrementalData(lastSyncTime, deviceId));
        } catch (Exception e) {
            log.error("增量数据下载失败", e);
            return R.fail("数据下载失败: " + e.getMessage());
        }
    }

    @PostMapping("/sync/resolve-conflicts")
    @SaCheckPermission("oa:sync:resolve")
    @RepeatSubmit.Disabled
    public R<Void> resolveConflicts(@RequestBody SyncResultDTO.ConflictDetail[] conflicts) {
        try {
            syncService.resolveConflicts(conflicts);
            return R.ok();
        } catch (Exception e) {
            log.error("冲突解决失败", e);
            return R.fail("冲突解决失败: " + e.getMessage());
        }
    }
}
