package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.holiday.domain.DayTypeInfo;
import com.cloudflow.oa.domain.vo.VehicleUsageVO;
import com.cloudflow.oa.domain.vo.VehicleVO;
import com.cloudflow.oa.domain.vo.MeetingViews;
import com.cloudflow.oa.domain.vo.VehicleScheduleItemVO;
import com.cloudflow.oa.service.remote.OaAuthReferenceClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * OA 远端基础数据查询门面，封装对 cloudflow-auth 的 Feign 调用与数据组装。
 */
@Service
@RequiredArgsConstructor
public class OaRemoteReferenceService {

    private static final Set<String> PHOTO_EXTENSIONS = Set.of("png", "jpg", "jpeg");

    private final OaAuthReferenceClient authClient;

    public List<OaRemoteModels.UserOptionVO> listUsersByIds(Long tenantId, Collection<Long> userIds, boolean includeInactive) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> distinctIds = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return Collections.emptyList();
        }
        OaRemoteModels.UserIdsReq req = new OaRemoteModels.UserIdsReq();
        req.setTenantId(tenantId);
        req.setUserIds(distinctIds);
        req.setIncludeInactive(includeInactive);
        R<List<OaRemoteModels.UserOptionVO>> res = authClient.listUsersByIds(req);
        return res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
    }

    public List<OaRemoteModels.UserOptionVO> listUsersByDepts(Long tenantId, Collection<Long> deptIds, boolean includeInactive) {
        if (deptIds == null || deptIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> distinctDeptIds = deptIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctDeptIds.isEmpty()) {
            return Collections.emptyList();
        }
        OaRemoteModels.UserIdsReq req = new OaRemoteModels.UserIdsReq();
        req.setTenantId(tenantId);
        req.setDeptIds(distinctDeptIds);
        req.setIncludeInactive(includeInactive);
        R<List<OaRemoteModels.UserOptionVO>> res = authClient.listUsersByIds(req);
        return res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
    }

    public List<OaRemoteModels.UserOptionVO> listAllUsers(Long tenantId, boolean includeInactive) {
        OaRemoteModels.UserIdsReq req = new OaRemoteModels.UserIdsReq();
        req.setTenantId(tenantId);
        req.setIncludeInactive(includeInactive);
        R<List<OaRemoteModels.UserOptionVO>> res = authClient.listUsersByIds(req);
        return res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
    }

    public Map<Long, OaRemoteModels.UserOptionVO> userMap(Long tenantId, Collection<Long> userIds, boolean includeInactive) {
        List<OaRemoteModels.UserOptionVO> users = listUsersByIds(tenantId, userIds, includeInactive);
        Map<Long, OaRemoteModels.UserOptionVO> map = new LinkedHashMap<>();
        for (OaRemoteModels.UserOptionVO user : users) {
            if (user != null && user.getUserId() != null) {
                map.put(user.getUserId(), user);
            }
        }
        return map;
    }

    public List<OaRemoteModels.UserOptionVO> listUsersByRoles(Long tenantId, List<String> roleKeys, Long deptId, Long userId) {
        if (roleKeys == null || roleKeys.isEmpty()) {
            return Collections.emptyList();
        }
        OaRemoteModels.RoleUsersReq req = new OaRemoteModels.RoleUsersReq();
        req.setTenantId(tenantId);
        req.setRoleKeys(roleKeys);
        req.setDeptId(deptId);
        req.setUserId(userId);
        R<List<OaRemoteModels.UserOptionVO>> res = authClient.listUsersByRoles(req);
        return res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
    }

    public boolean hasPermission(Long tenantId, Long userId, String permission, boolean includeAdmin, boolean requireActiveDept) {
        if (userId == null || !StringUtils.hasText(permission)) {
            return false;
        }
        OaRemoteModels.PermissionUsersReq req = new OaRemoteModels.PermissionUsersReq();
        req.setTenantId(tenantId);
        req.setUserId(userId);
        req.setPermission(permission);
        req.setIncludeAdmin(includeAdmin);
        req.setRequireActiveDept(requireActiveDept);
        R<List<OaRemoteModels.UserOptionVO>> res = authClient.listUsersByPermission(req);
        return res != null && res.isSuccess() && res.getData() != null && !res.getData().isEmpty();
    }

    public List<OaRemoteModels.DeptDetailVO> listDepts(Long tenantId, boolean onlyActive, Long deptId, List<Long> deptIds) {
        OaRemoteModels.DeptQueryReq req = new OaRemoteModels.DeptQueryReq();
        req.setTenantId(tenantId);
        req.setOnlyActive(onlyActive);
        req.setDeptId(deptId);
        req.setDeptIds(deptIds);
        R<List<OaRemoteModels.DeptDetailVO>> res = authClient.listDepts(req);
        return res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
    }

    public List<Map<String, Object>> selectExpectedReaders(Long tenantId, String scopeType, List<String> scopeValues, boolean includeNickName) {
        List<OaRemoteModels.UserOptionVO> users;
        if ("ALL".equalsIgnoreCase(scopeType)) {
            users = listAllUsers(tenantId, false);
        } else if ("DEPT".equalsIgnoreCase(scopeType)) {
            List<Long> deptIds = new ArrayList<>();
            if (scopeValues != null) {
                for (String value : scopeValues) {
                    if (StringUtils.hasText(value) && value.trim().matches("\\d+")) {
                        deptIds.add(Long.valueOf(value.trim()));
                    }
                }
            }
            users = listUsersByDepts(tenantId, deptIds, false);
        } else if ("ROLE".equalsIgnoreCase(scopeType)) {
            users = listUsersByRoles(tenantId, scopeValues, null, null);
        } else {
            users = Collections.emptyList();
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (OaRemoteModels.UserOptionVO user : users) {
            if (user == null || user.getUserId() == null || !seen.add(user.getUserId())) {
                continue;
            }
            String displayName = StringUtils.hasText(user.getNickName()) ? user.getNickName()
                    : (user.getUserName() != null ? user.getUserName() : "");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("userId", user.getUserId());
            if (includeNickName) {
                item.put("userName", user.getUserName() != null ? user.getUserName() : "");
                item.put("nickName", displayName);
            } else {
                item.put("userName", displayName);
            }
            item.put("deptName", user.getDeptName() != null ? user.getDeptName() : "");
            rows.add(item);
        }
        return rows;
    }

    public boolean photoAllowed(Long tenantId, Long roomId, Long fileId) {
        if (roomId == null || fileId == null) {
            return false;
        }
        R<OaRemoteModels.FileDetailVO> res = authClient.getFileMetadata(fileId, tenantId);
        OaRemoteModels.FileDetailVO file = res != null && res.isSuccess() ? res.getData() : null;
        if (file == null) {
            return false;
        }
        String fileType = file.getFileType() == null ? "" : file.getFileType().toLowerCase(Locale.ROOT);
        return "OA_MEETING_ROOM".equals(file.getBizType())
                && Objects.equals(String.valueOf(roomId), file.getBizId())
                && "PRIVATE".equals(file.getAccessType())
                && PHOTO_EXTENSIONS.contains(fileType);
    }

    public boolean calendarAllowed(Long tenantId, Long calendarId) {
        if (calendarId == null) {
            return false;
        }
        R<List<OaRemoteModels.HolidayCalendarSummaryVO>> res = authClient.listHolidayCalendars(tenantId, calendarId, true);
        return res != null && res.isSuccess() && res.getData() != null && !res.getData().isEmpty();
    }

    public List<MeetingViews.CalendarOption> listEnabledCalendars(Long tenantId) {
        R<List<OaRemoteModels.HolidayCalendarSummaryVO>> res = authClient.listHolidayCalendars(tenantId, null, true);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            return Collections.emptyList();
        }
        List<OaRemoteModels.HolidayCalendarSummaryVO> list = new ArrayList<>(res.getData());
        list.sort(java.util.Comparator.comparing(OaRemoteModels.HolidayCalendarSummaryVO::getCalendarId));
        return list.stream()
                .map(item -> new MeetingViews.CalendarOption(item.getCalendarId(), item.getCalendarName()))
                .toList();
    }

    public DayTypeInfo calendarFact(Long tenantId, Long calendarId, LocalDate date) {
        if (calendarId == null || date == null) {
            return null;
        }
        R<OaRemoteModels.HolidayCalendarFactVO> res = authClient.getHolidayCalendarFact(tenantId, calendarId, date);
        OaRemoteModels.HolidayCalendarFactVO fact = res != null && res.isSuccess() ? res.getData() : null;
        if (fact == null || !"ENABLED".equals(fact.getStatus()) || fact.getDateType() == null) {
            return null;
        }
        DayTypeInfo info = new DayTypeInfo();
        info.setDate(date);
        info.setDateType(fact.getDateType());
        info.setHolidayName(fact.getHolidayName());
        info.setTriplePayFlag(fact.getTriplePayFlag());
        return info;
    }

    public boolean meetingApproverAllowed(Long tenantId, Long userId) {
        return hasPermission(tenantId, userId, "workflow:task:complete", true, true);
    }

    public void hydrateVehicles(Long tenantId, List<VehicleVO> vehicles) {
        if (vehicles == null || vehicles.isEmpty()) {
            return;
        }
        Set<Long> userIds = new LinkedHashSet<>();
        for (VehicleVO vehicle : vehicles) {
            if (vehicle == null) {
                continue;
            }
            if (vehicle.getCurrentApplicantId() != null) {
                userIds.add(vehicle.getCurrentApplicantId());
            }
            if (vehicle.getCurrentDriverId() != null) {
                userIds.add(vehicle.getCurrentDriverId());
            }
        }
        if (userIds.isEmpty()) {
            return;
        }
        Map<Long, OaRemoteModels.UserOptionVO> users = userMap(tenantId, userIds, true);
        for (VehicleVO vehicle : vehicles) {
            if (vehicle == null) {
                continue;
            }
            if (vehicle.getCurrentApplicantId() != null) {
                vehicle.setCurrentUserName(displayName(users.get(vehicle.getCurrentApplicantId())));
            }
            if (vehicle.getCurrentDriverId() != null) {
                vehicle.setCurrentDriverName(displayName(users.get(vehicle.getCurrentDriverId())));
            }
        }
    }

    public void hydrateVehicleUsage(Long tenantId, VehicleUsageVO usage) {
        if (usage != null) {
            hydrateVehicleUsages(tenantId, List.of(usage));
        }
    }

    public void hydrateVehicleUsages(Long tenantId, List<VehicleUsageVO> usages) {
        if (usages == null || usages.isEmpty()) {
            return;
        }
        Set<Long> userIds = new LinkedHashSet<>();
        for (VehicleUsageVO usage : usages) {
            if (usage == null) {
                continue;
            }
            if (usage.getApplicantId() != null) {
                userIds.add(usage.getApplicantId());
            }
            if (usage.getDriverId() != null) {
                userIds.add(usage.getDriverId());
            }
        }
        if (userIds.isEmpty()) {
            return;
        }
        Map<Long, OaRemoteModels.UserOptionVO> users = userMap(tenantId, userIds, true);
        for (VehicleUsageVO usage : usages) {
            if (usage == null) {
                continue;
            }
            if (usage.getApplicantId() != null) {
                OaRemoteModels.UserOptionVO applicant = users.get(usage.getApplicantId());
                if (applicant != null) {
                    usage.setDeptId(applicant.getDeptId());
                    usage.setApplicantName(displayName(applicant));
                }
            }
            if (usage.getDriverId() != null) {
                OaRemoteModels.UserOptionVO driver = users.get(usage.getDriverId());
                if (driver != null) {
                    usage.setDriverName(displayName(driver));
                }
            }
        }
    }

    public void hydrateVehicleSchedules(Long tenantId, List<VehicleScheduleItemVO> schedules) {
        if (schedules == null || schedules.isEmpty()) {
            return;
        }
        Set<Long> userIds = new LinkedHashSet<>();
        for (VehicleScheduleItemVO item : schedules) {
            if (item == null) {
                continue;
            }
            if (item.getApplicantId() != null) {
                userIds.add(item.getApplicantId());
            }
            if (item.getDriverId() != null) {
                userIds.add(item.getDriverId());
            }
        }
        if (userIds.isEmpty()) {
            return;
        }
        Map<Long, OaRemoteModels.UserOptionVO> users = userMap(tenantId, userIds, true);
        for (VehicleScheduleItemVO item : schedules) {
            if (item == null) {
                continue;
            }
            if (item.getApplicantId() != null) {
                item.setApplicantName(displayName(users.get(item.getApplicantId())));
            }
            if (item.getDriverId() != null) {
                item.setDriverName(displayName(users.get(item.getDriverId())));
            }
        }
    }

    public static String displayName(OaRemoteModels.UserOptionVO user) {
        if (user == null) {
            return null;
        }
        if (StringUtils.hasText(user.getNickName())) {
            return user.getNickName();
        }
        return user.getUserName();
    }
}
