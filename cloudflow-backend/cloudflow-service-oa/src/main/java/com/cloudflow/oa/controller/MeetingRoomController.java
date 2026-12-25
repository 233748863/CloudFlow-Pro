package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.dto.MeetingCommands;
import com.cloudflow.oa.domain.dto.MeetingRoomRequest;
import com.cloudflow.oa.domain.vo.MeetingRoomPhotoVO;
import com.cloudflow.oa.domain.vo.MeetingRoomVO;
import com.cloudflow.oa.domain.vo.MeetingViews;
import com.cloudflow.oa.service.IMeetingRoomService;
import com.cloudflow.oa.service.impl.OaMeetingRoomPhotoService;
import com.cloudflow.oa.service.impl.OaMeetingRoomRuleService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 会议室管理统一控制器（档案 + 预约规则 + 私有照片）
 */
@RestController
@RequestMapping("/meeting-room")
@RequiredArgsConstructor
public class MeetingRoomController {

    private final IMeetingRoomService meetingRoomService;
    private final OaMeetingRoomRuleService rules;
    private final OaMeetingRoomPhotoService photos;

    @GetMapping("/list")
    @SaCheckPermission("oa:meeting-room:list")
    public R<List<MeetingRoomVO>> list() {
        return R.ok(meetingRoomService.list().stream().map(MeetingRoomVO::from).toList());
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:meeting-room:list")
    public R<MeetingRoomVO> getById(@PathVariable("id") Long id) {
        return R.ok(MeetingRoomVO.from(meetingRoomService.getById(id)));
    }

    @SysLog("新增会议室")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("oa:meeting-room:add")
    public R<Boolean> add(@RequestBody MeetingRoomRequest request) {
        return R.ok(meetingRoomService.createRoom(request.toEntity()));
    }

    @SysLog("编辑会议室")
    @RepeatSubmit
    @PutMapping
    @SaCheckPermission("oa:meeting-room:edit")
    public R<Boolean> edit(@RequestBody MeetingRoomRequest request) {
        return R.ok(meetingRoomService.updateRoom(request.toEntity()));
    }

    @SysLog("删除会议室")
    @RepeatSubmit
    @DeleteMapping("/{id}")
    @SaCheckPermission("oa:meeting-room:remove")
    public R<Boolean> remove(@PathVariable("id") Long id, @RequestParam("version") Integer version) {
        return R.ok(meetingRoomService.removeRoom(id, version));
    }

    @GetMapping("/calendars")
    @SaCheckPermission("oa:meeting:room-manage")
    public R<PageResult<MeetingViews.CalendarOption>> calendars(
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "50") int pageSize) {
        return R.ok(rules.calendars(pageNum, pageSize));
    }

    @PostMapping("/{id}/booking-rule/preview")
    @SaCheckPermission("oa:meeting:room-manage")
    @RepeatSubmit.Disabled
    public R<MeetingViews.RulePreview> preview(@PathVariable("id") Long id, @RequestBody MeetingCommands.Rule command) {
        return R.ok(rules.preview(id, command));
    }

    @PutMapping("/{id}/booking-rule")
    @SaCheckPermission("oa:meeting:room-manage")
    @RepeatSubmit
    @SysLog("配置会议室预约规则")
    public R<MeetingRoomVO> saveRule(@PathVariable("id") Long id, @RequestBody MeetingCommands.Rule command) {
        return R.ok(MeetingRoomVO.from(rules.save(id, command)));
    }

    @PostMapping(value = "/{roomId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SaCheckPermission("oa:meeting:room-manage")
    @RepeatSubmit
    @SysLog("上传会议室私有照片")
    public R<MeetingRoomPhotoVO> uploadPhoto(@PathVariable("roomId") Long roomId, @RequestPart("file") MultipartFile file) {
        return R.ok(photos.upload(roomId, file));
    }

    @GetMapping("/{roomId}/photo")
    @SaCheckPermission(value = {"oa:meeting:board", "oa:meeting:mine", "oa:meeting-room:list"}, mode = SaMode.OR)
    public void photoContent(@PathVariable("roomId") Long roomId, HttpServletResponse response) {
        photos.content(roomId, response);
    }
}
