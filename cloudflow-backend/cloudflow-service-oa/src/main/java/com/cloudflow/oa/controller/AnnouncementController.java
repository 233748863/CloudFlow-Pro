package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.config.properties.OaProperties;
import com.cloudflow.oa.domain.SysAnnouncement;
import com.cloudflow.oa.domain.dto.AnnouncementRequest;
import com.cloudflow.oa.domain.vo.AnnouncementManagePageVO;
import com.cloudflow.oa.domain.vo.AnnouncementVO;
import com.cloudflow.oa.domain.vo.ReadStatsVO;
import com.cloudflow.oa.service.ISysAnnouncementService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 公告管理控制器
 */
@RestController
@RequestMapping("/announcement")
@RequiredArgsConstructor
public class AnnouncementController {

    private final ISysAnnouncementService sysAnnouncementService;
    private final OaProperties oaProperties;

    @GetMapping("/my-list")
    @SaCheckPermission("oa:announcement:list")
    public R<List<AnnouncementVO>> getMyList() {
        List<SysAnnouncement> items = sysAnnouncementService.getMyAnnouncements(UserContext.getUserId());
        return R.ok(items.stream().map(AnnouncementVO::from).toList());
    }

    @GetMapping("/public")
    @SaIgnore
    public R<List<AnnouncementVO>> getPublicList(@RequestParam(defaultValue = "20") Integer limit) {
        if (!Boolean.TRUE.equals(oaProperties.getAnnouncement().getAllowAnonymousRead())) {
            return R.fail("当前租户未开放匿名公告访问");
        }
        List<SysAnnouncement> items = sysAnnouncementService.getPublicAnnouncements(limit);
        return R.ok(items.stream().map(AnnouncementVO::from).toList());
    }

    @PostMapping("/read/{id}")
    @SaCheckPermission("oa:announcement:list")
    @RepeatSubmit.Disabled
    public R<Boolean> read(@PathVariable("id") Long id) {
        return R.ok(sysAnnouncementService.readAnnouncement(id, UserContext.getUserId()));
    }

    @SysLog("发布公告")
    @RepeatSubmit
    @PostMapping("/publish")
    @SaCheckPermission("oa:announcement:publish")
    public R<Boolean> publish(@RequestBody AnnouncementRequest request) {
        SysAnnouncement announcement = request.toEntity();
        announcement.setSenderId(UserContext.getUserId());
        announcement.setCreateBy(String.valueOf(UserContext.getUserId()));
        return R.ok(sysAnnouncementService.publish(announcement));
    }

    @GetMapping("/manage-list")
    @SaCheckPermission("oa:announcement:manage")
    public R<AnnouncementManagePageVO> getManageList(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        return R.ok(sysAnnouncementService.getManageList(title, type, status, page, size));
    }

    @SysLog("编辑公告")
    @PutMapping
    @SaCheckPermission("oa:announcement:edit")
    public R<Boolean> update(@RequestBody AnnouncementRequest request) {
        return R.ok(sysAnnouncementService.updateAnnouncement(request.toEntity()));
    }

    @SysLog("删除公告")
    @DeleteMapping("/{id}")
    @SaCheckPermission("oa:announcement:remove")
    public R<Boolean> delete(@PathVariable("id") Long id) {
        return R.ok(sysAnnouncementService.removeById(id));
    }

    @SysLog("撤销公告")
    @PostMapping("/revoke/{id}")
    @RepeatSubmit
    @SaCheckPermission("oa:announcement:revoke")
    public R<Boolean> revoke(@PathVariable("id") Long id) {
        return R.ok(sysAnnouncementService.revokeAnnouncement(id));
    }

    @SysLog("切换公告置顶")
    @PostMapping("/toggle-top/{id}")
    @RepeatSubmit
    @SaCheckPermission("oa:announcement:edit")
    public R<Boolean> toggleTop(@PathVariable("id") Long id) {
        return R.ok(sysAnnouncementService.toggleTop(id));
    }

    @GetMapping("/read-stats/{id}")
    @SaCheckPermission("oa:announcement:manage")
    public R<ReadStatsVO> getReadStats(@PathVariable("id") Long id) {
        return R.ok(sysAnnouncementService.getReadStats(id));
    }
}
