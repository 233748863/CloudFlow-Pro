package com.cloudflow.hr.client;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.hr.client.dto.HrRemoteModels;
import java.time.LocalDate;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-auth", path = "/inner/auth/reference", contextId = "hrAuthReferenceClient")
public interface HrAuthReferenceClient {

    @GetMapping("/dict-data")
    R<List<HrRemoteModels.DictDataVO>> listDictData(@RequestParam("tenantId") Long tenantId,
                                                    @RequestParam("dictType") String dictType,
                                                    @RequestParam("includeSystemTenant") boolean includeSystemTenant);

    @GetMapping("/posts")
    R<List<HrRemoteModels.PostVO>> listPosts(@RequestParam("tenantId") Long tenantId,
                                             @RequestParam("onlyActive") boolean onlyActive,
                                             @RequestParam(value = "postId", required = false) Long postId,
                                             @RequestParam(value = "postIds", required = false) List<Long> postIds);

    @PostMapping("/users/by-ids")
    R<List<HrRemoteModels.UserOptionVO>> listUsersByIds(@RequestBody HrRemoteModels.UserIdsReq req);

    @GetMapping("/users/by-role")
    R<List<HrRemoteModels.UserOptionVO>> listUsersByRole(@RequestParam("tenantId") Long tenantId,
                                                         @RequestParam("roleKey") String roleKey);

    @PostMapping("/users/by-permission")
    R<List<HrRemoteModels.UserOptionVO>> listUsersByPermission(@RequestBody HrRemoteModels.PermissionUsersReq req);

    @PostMapping("/depts")
    R<List<HrRemoteModels.DeptDetailVO>> listDepts(@RequestBody HrRemoteModels.DeptQueryReq req);

    @GetMapping("/holidays/calendar-fact")
    R<HrRemoteModels.HolidayCalendarFactVO> getHolidayCalendarFact(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("calendarId") Long calendarId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date);

    @GetMapping("/holidays/default-calendar")
    R<Long> getDefaultHolidayCalendarId(@RequestParam("tenantId") Long tenantId);

    @GetMapping("/messages/internal")
    R<List<HrRemoteModels.MessageRecordVO>> listInternalMessages(@RequestParam("tenantId") Long tenantId,
                                                                 @RequestParam("receiverId") Long receiverId,
                                                                 @RequestParam("unreadOnly") boolean unreadOnly,
                                                                 @RequestParam("limit") int limit);

    @GetMapping("/messages/unread-count")
    R<Long> countUnreadInternalMessages(@RequestParam("tenantId") Long tenantId,
                                        @RequestParam("receiverId") Long receiverId);

    @PostMapping("/files/insert")
    R<Long> insertFile(@RequestBody HrRemoteModels.FileInsertReq req);

    @GetMapping("/files/{fileId}/metadata")
    R<HrRemoteModels.FileDetailVO> getFileMetadata(@PathVariable("fileId") Long fileId,
                                                   @RequestParam("tenantId") Long tenantId);

    @PostMapping("/files/list-by-biz")
    R<List<HrRemoteModels.FileDetailVO>> listFilesByBiz(@RequestBody HrRemoteModels.FileBizQueryReq req);

    @PostMapping("/files/count-owned")
    R<Integer> countOwnedFiles(@RequestBody HrRemoteModels.FileCountOwnedReq req);

    @PostMapping("/files/bind")
    R<Integer> bindFile(@RequestBody HrRemoteModels.FileBindReq req);

    @PostMapping("/files/retire")
    R<Integer> retireFile(@RequestBody HrRemoteModels.FileRetireReq req);

    @PostMapping("/files/match-hash")
    R<List<Long>> matchFileIdsByHash(@RequestBody HrRemoteModels.FileHashMatchReq req);
}
