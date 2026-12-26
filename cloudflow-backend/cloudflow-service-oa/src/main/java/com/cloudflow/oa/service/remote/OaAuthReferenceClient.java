package com.cloudflow.oa.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDate;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-auth", path = "/inner/auth/reference", contextId = "oaAuthReferenceClient")
public interface OaAuthReferenceClient {

    @GetMapping("/dict-data")
    R<List<OaRemoteModels.DictDataVO>> listDictData(@RequestParam("tenantId") Long tenantId,
                                                    @RequestParam("dictType") String dictType,
                                                    @RequestParam("includeSystemTenant") boolean includeSystemTenant);

    @PostMapping("/users/by-ids")
    R<List<OaRemoteModels.UserOptionVO>> listUsersByIds(@RequestBody OaRemoteModels.UserIdsReq req);

    @GetMapping("/users/by-role")
    R<List<OaRemoteModels.UserOptionVO>> listUsersByRole(@RequestParam("tenantId") Long tenantId,
                                                         @RequestParam("roleKey") String roleKey);

    @PostMapping("/users/by-roles")
    R<List<OaRemoteModels.UserOptionVO>> listUsersByRoles(@RequestBody OaRemoteModels.RoleUsersReq req);

    @PostMapping("/users/by-permission")
    R<List<OaRemoteModels.UserOptionVO>> listUsersByPermission(@RequestBody OaRemoteModels.PermissionUsersReq req);

    @PostMapping("/depts")
    R<List<OaRemoteModels.DeptDetailVO>> listDepts(@RequestBody OaRemoteModels.DeptQueryReq req);

    @GetMapping("/holidays/calendar-fact")
    R<OaRemoteModels.HolidayCalendarFactVO> getHolidayCalendarFact(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("calendarId") Long calendarId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date);

    @GetMapping("/holidays/calendars")
    R<List<OaRemoteModels.HolidayCalendarSummaryVO>> listHolidayCalendars(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam(value = "calendarId", required = false) Long calendarId,
            @RequestParam("onlyEnabled") boolean onlyEnabled);

    @GetMapping("/messages/internal")
    R<List<OaRemoteModels.MessageRecordVO>> listInternalMessages(@RequestParam("tenantId") Long tenantId,
                                                                 @RequestParam("receiverId") Long receiverId,
                                                                 @RequestParam("unreadOnly") boolean unreadOnly,
                                                                 @RequestParam("limit") int limit);

    @GetMapping("/messages/unread-count")
    R<Long> countUnreadInternalMessages(@RequestParam("tenantId") Long tenantId,
                                        @RequestParam("receiverId") Long receiverId);

    @GetMapping("/messages/daily-trends")
    R<List<OaRemoteModels.DailyCountVO>> listDailyMessageTrends(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam(value = "receiverId", required = false) Long receiverId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate);

    @PostMapping("/messages/mark-read")
    R<Integer> markInternalMessageRead(@RequestBody OaRemoteModels.MarkMessageReadReq req);

    @GetMapping("/business-rules/version")
    R<OaRemoteModels.RuleVersionVO> getPublishedRuleVersion(@RequestParam("tenantId") Long tenantId,
                                                            @RequestParam("ruleCode") String ruleCode);

    @GetMapping("/portal/identity")
    R<OaRemoteModels.PortalIdentityVO> getPortalIdentity(@RequestParam("tenantId") Long tenantId,
                                                         @RequestParam("portalUserId") Long portalUserId);

    @PostMapping("/contacts/search")
    R<OaRemoteModels.ContactPageVO> searchContacts(@RequestBody OaRemoteModels.ContactSearchReq req);

    @GetMapping("/contacts/detail")
    R<OaRemoteModels.ContactRowVO> getContactDetail(@RequestParam("tenantId") Long tenantId,
                                                    @RequestParam("userId") Long userId);

    @GetMapping("/contacts/detail/plaintext")
    R<OaRemoteModels.ContactRowVO> getContactDetailPlaintext(@RequestParam("tenantId") Long tenantId,
                                                             @RequestParam("userId") Long userId);

    @PostMapping("/files/insert")
    R<Long> insertFile(@RequestBody OaRemoteModels.FileInsertReq req);

    @GetMapping("/files/{fileId}/metadata")
    R<OaRemoteModels.FileDetailVO> getFileMetadata(@PathVariable("fileId") Long fileId,
                                                   @RequestParam("tenantId") Long tenantId);

    @PostMapping("/files/list-by-biz")
    R<List<OaRemoteModels.FileDetailVO>> listFilesByBiz(@RequestBody OaRemoteModels.FileBizQueryReq req);
}
