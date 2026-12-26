package com.cloudflow.auth.controller.inner;

import com.cloudflow.auth.domain.SysFile;
import com.cloudflow.auth.domain.dto.InnerAuthReferenceRequests;
import com.cloudflow.auth.domain.vo.InnerAuthReferenceModels;
import com.cloudflow.auth.domain.vo.InnerDictDataVO;
import com.cloudflow.auth.domain.vo.InnerPostVO;
import com.cloudflow.auth.mapper.InnerAuthReferenceMapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证中心公共基础数据与附件元信息内部查询接口，供各业务服务通过 Feign 调用，消除跨库直查 sys_* 表。
 */
@RestController
@RequestMapping("/inner/auth/reference")
@RequiredArgsConstructor
public class InnerAuthReferenceController {

    private static final String ALLOWED_CALLERS =
            "${cloudflow.security.inner.auth.directory-callers:cloudflow-service-workflow,cloudflow-service-oa,cloudflow-service-hr,cloudflow-service-crm}";

    private final InnerAuthReferenceMapper referenceMapper;

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/dict-data")
    public R<List<InnerDictDataVO>> listDictData(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                 @RequestParam("dictType") String dictType,
                                                 @RequestParam(value = "includeSystemTenant", defaultValue = "false") boolean includeSystemTenant) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectActiveDictData(resolvedTenantId, dictType, includeSystemTenant));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/posts")
    public R<List<InnerPostVO>> listPosts(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                          @RequestParam(value = "onlyActive", defaultValue = "false") boolean onlyActive,
                                          @RequestParam(value = "postId", required = false) Long postId,
                                          @RequestParam(value = "postIds", required = false) List<Long> postIds) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectPosts(resolvedTenantId, onlyActive, postId, postIds));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/users/by-ids")
    public R<List<InnerAuthReferenceModels.UserOptionVO>> listUsersByIds(@RequestBody InnerAuthReferenceRequests.UserIdsReq req) {
        if (req == null) {
            return R.ok(Collections.emptyList());
        }
        Long tenantId = req.getTenantId() != null ? req.getTenantId() : UserContext.getTenantId();
        boolean hasUserIds = req.getUserIds() != null && !req.getUserIds().isEmpty();
        boolean hasDeptIds = req.getDeptIds() != null && !req.getDeptIds().isEmpty();
        if (!hasUserIds && !hasDeptIds && req.getUserIds() != null) {
            return R.ok(Collections.emptyList());
        }
        return R.ok(referenceMapper.selectUsersByIds(tenantId, req.getUserIds(), req.getDeptIds(), req.isIncludeInactive()));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/users/by-role")
    public R<List<InnerAuthReferenceModels.UserOptionVO>> listUsersByRole(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                                          @RequestParam("roleKey") String roleKey) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectUsersByRole(resolvedTenantId, roleKey));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/users/by-roles")
    public R<List<InnerAuthReferenceModels.UserOptionVO>> listUsersByRoles(@RequestBody InnerAuthReferenceRequests.RoleUsersReq req) {
        if (req == null || req.getRoleKeys() == null || req.getRoleKeys().isEmpty()) {
            return R.ok(Collections.emptyList());
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(referenceMapper.selectUsersByRoles(req));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/users/by-permission")
    public R<List<InnerAuthReferenceModels.UserOptionVO>> listUsersByPermission(@RequestBody InnerAuthReferenceRequests.PermissionUsersReq req) {
        if (req == null || req.getPermission() == null || req.getPermission().isBlank()) {
            return R.ok(Collections.emptyList());
        }
        Long tenantId = req.getTenantId() != null ? req.getTenantId() : UserContext.getTenantId();
        return R.ok(referenceMapper.selectUsersByPermission(
                tenantId, req.getPermission(), req.getDeptId(), req.getUserId(), req.isIncludeAdmin(), req.isRequireActiveDept()));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/depts")
    public R<List<InnerAuthReferenceModels.DeptDetailVO>> listDepts(@RequestBody(required = false) InnerAuthReferenceRequests.DeptQueryReq req) {
        InnerAuthReferenceRequests.DeptQueryReq effective = req != null ? req : new InnerAuthReferenceRequests.DeptQueryReq();
        Long tenantId = effective.getTenantId() != null ? effective.getTenantId() : UserContext.getTenantId();
        return R.ok(referenceMapper.selectDepts(tenantId, effective.isOnlyActive(), effective.getDeptId(), effective.getDeptIds()));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/holidays/calendar-fact")
    public R<InnerAuthReferenceModels.HolidayCalendarFactVO> getHolidayCalendarFact(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam("calendarId") Long calendarId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectHolidayCalendarFact(resolvedTenantId, calendarId, date));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/holidays/default-calendar")
    public R<Long> getDefaultHolidayCalendarId(@RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectDefaultHolidayCalendarId(resolvedTenantId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/holidays/calendars")
    public R<List<InnerAuthReferenceModels.HolidayCalendarSummaryVO>> listHolidayCalendars(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "calendarId", required = false) Long calendarId,
            @RequestParam(value = "onlyEnabled", defaultValue = "false") boolean onlyEnabled) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectHolidayCalendars(resolvedTenantId, calendarId, onlyEnabled));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/messages/internal")
    public R<List<InnerAuthReferenceModels.MessageRecordVO>> listInternalMessages(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam("receiverId") Long receiverId,
            @RequestParam(value = "unreadOnly", defaultValue = "false") boolean unreadOnly,
            @RequestParam(value = "limit", defaultValue = "20") int limit) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return R.ok(referenceMapper.selectInternalMessages(resolvedTenantId, receiverId, unreadOnly, safeLimit));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/messages/unread-count")
    public R<Long> countUnreadInternalMessages(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                               @RequestParam("receiverId") Long receiverId) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.countUnreadInternalMessages(resolvedTenantId, receiverId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/messages/daily-trends")
    public R<List<InnerAuthReferenceModels.DailyCountVO>> listDailyMessageTrends(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "receiverId", required = false) Long receiverId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectDailyMessageTrends(resolvedTenantId, receiverId, startDate, endDate));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/messages/mark-read")
    public R<Integer> markInternalMessageRead(@RequestBody InnerAuthReferenceRequests.MarkMessageReadReq req) {
        if (req == null || req.getRecordId() == null || req.getReceiverId() == null) {
            return R.ok(0);
        }
        Long resolvedTenantId = req.getTenantId() != null ? req.getTenantId() : UserContext.getTenantId();
        return R.ok(referenceMapper.markInternalMessageRead(resolvedTenantId, req.getReceiverId(), req.getRecordId()));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/business-rules/version")
    public R<InnerAuthReferenceModels.RuleVersionVO> getPublishedRuleVersion(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam("ruleCode") String ruleCode) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectPublishedRuleVersion(resolvedTenantId, ruleCode));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/portal/identity")
    public R<InnerAuthReferenceModels.PortalIdentityVO> getPortalIdentity(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("portalUserId") Long portalUserId) {
        return R.ok(referenceMapper.selectPortalIdentity(tenantId, portalUserId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/contacts/search")
    public R<InnerAuthReferenceModels.ContactPageVO> searchContacts(@RequestBody InnerAuthReferenceRequests.ContactSearchReq req) {
        InnerAuthReferenceRequests.ContactSearchReq effective = req != null ? req : new InnerAuthReferenceRequests.ContactSearchReq();
        if (effective.getTenantId() == null) {
            effective.setTenantId(UserContext.getTenantId());
        }
        if (effective.getLimit() <= 0 || effective.getLimit() > 500) {
            effective.setLimit(50);
        }
        if (effective.getOffset() < 0) {
            effective.setOffset(0);
        }
        long total = referenceMapper.countContacts(effective);
        List<InnerAuthReferenceModels.ContactRowVO> records = total > 0
                ? referenceMapper.selectContacts(effective)
                : Collections.emptyList();
        InnerAuthReferenceModels.ContactPageVO page = new InnerAuthReferenceModels.ContactPageVO();
        page.setTotal(total);
        page.setRecords(records);
        return R.ok(page);
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/contacts/detail")
    public R<InnerAuthReferenceModels.ContactRowVO> getContactDetail(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                                     @RequestParam("userId") Long userId) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectContactDetail(resolvedTenantId, userId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/contacts/detail/plaintext")
    public R<InnerAuthReferenceModels.ContactRowVO> getContactDetailPlaintext(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                                              @RequestParam("userId") Long userId) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        InnerAuthReferenceModels.ContactRowVO detail = referenceMapper.selectContactDetail(resolvedTenantId, userId);
        if (detail != null) {
            SensitiveContext.allowPlaintextForCurrentRequest();
        }
        return R.ok(detail);
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/files/insert")
    public R<Long> insertFile(@RequestBody InnerAuthReferenceRequests.FileInsertReq req) {
        SysFile file = new SysFile();
        file.setTenantId(req.getTenantId() != null ? req.getTenantId() : UserContext.getTenantId());
        file.setFileName(req.getFileName());
        file.setFilePath(req.getFilePath());
        file.setUrl(req.getUrl() != null ? req.getUrl() : "");
        file.setFileSize(req.getFileSize());
        file.setFileType(req.getFileType());
        file.setFileHash(req.getFileHash());
        file.setCreateBy(req.getCreateBy());
        file.setRemark(req.getRemark() != null ? req.getRemark() : "hr-pdf");
        referenceMapper.insertSysFileRecord(file);
        return R.ok(file.getFileId());
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/files/{fileId}/metadata")
    public R<InnerAuthReferenceModels.FileDetailVO> getFileMetadata(@PathVariable("fileId") Long fileId,
                                                                    @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(referenceMapper.selectFileDetail(resolvedTenantId, fileId));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/files/list-by-biz")
    public R<List<InnerAuthReferenceModels.FileDetailVO>> listFilesByBiz(@RequestBody InnerAuthReferenceRequests.FileBizQueryReq req) {
        if (req == null) {
            return R.ok(Collections.emptyList());
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(referenceMapper.selectFilesByBiz(req));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/files/count-owned")
    public R<Integer> countOwnedFiles(@RequestBody InnerAuthReferenceRequests.FileCountOwnedReq req) {
        if (req == null || req.getFileIds() == null || req.getFileIds().isEmpty()) {
            return R.ok(0);
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(referenceMapper.countOwnedFiles(req));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/files/bind")
    public R<Integer> bindFile(@RequestBody InnerAuthReferenceRequests.FileBindReq req) {
        if (req == null || req.getFileId() == null) {
            return R.ok(0);
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(referenceMapper.bindInternalFile(req));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/files/retire")
    public R<Integer> retireFile(@RequestBody InnerAuthReferenceRequests.FileRetireReq req) {
        if (req == null || req.getFileId() == null) {
            return R.ok(0);
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(referenceMapper.retireInternalFile(req));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/files/match-hash")
    public R<List<Long>> matchFileIdsByHash(@RequestBody InnerAuthReferenceRequests.FileHashMatchReq req) {
        if (req == null || req.getFileIds() == null || req.getFileIds().isEmpty()) {
            return R.ok(Collections.emptyList());
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(referenceMapper.matchFileIdsByHash(req));
    }
}
