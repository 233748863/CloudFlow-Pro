package com.cloudflow.oa.service.impl;

import com.cloudflow.oa.domain.vo.OaIdentityReference;
import com.cloudflow.oa.domain.vo.ScheduleEventVO;
import com.cloudflow.oa.mapper.OaIdentityReferenceMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 日程参会人姓名批量解析器（通过 OaIdentityReferenceMapper 走认证中心内部接口，零跨库直查）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaScheduleAttendeeEnricher {

    private final OaIdentityReferenceMapper identities;
    private final ObjectMapper objectMapper;

    public void enrich(List<ScheduleEventVO> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        Map<ScheduleEventVO, List<Long>> parsedMap = new LinkedHashMap<>();
        Set<Long> allIds = new LinkedHashSet<>();
        for (ScheduleEventVO vo : events) {
            List<Long> ids = parseIds(vo.getAttendees());
            parsedMap.put(vo, ids);
            allIds.addAll(ids);
        }
        if (allIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameById = resolveNames(new ArrayList<>(allIds));
        for (Map.Entry<ScheduleEventVO, List<Long>> entry : parsedMap.entrySet()) {
            ScheduleEventVO vo = entry.getKey();
            List<Long> ids = entry.getValue();
            if (ids.isEmpty()) {
                vo.setAttendeeUsers(Collections.emptyList());
                vo.setAttendeeNames(Collections.emptyList());
                continue;
            }
            List<ScheduleEventVO.AttendeeItem> items = new ArrayList<>(ids.size());
            List<String> names = new ArrayList<>(ids.size());
            for (Long id : ids) {
                String name = nameById.getOrDefault(id, "用户 #" + id);
                items.add(new ScheduleEventVO.AttendeeItem(id, name));
                names.add(name);
            }
            vo.setAttendeeUsers(items);
            vo.setAttendeeNames(names);
        }
    }

    private Map<Long, String> resolveNames(List<Long> ids) {
        Map<Long, String> map = new LinkedHashMap<>();
        try {
            Long tenantId = OaRecordSupport.tenantId();
            List<OaIdentityReference> users = identities.users(ids, tenantId);
            if (users != null) {
                for (OaIdentityReference user : users) {
                    if (user != null && user.getId() != null && StringUtils.hasText(user.getName())) {
                        map.put(user.getId(), user.getName());
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("批量解析日程参会人姓名失败，降级返回标识: count={}, error={}", ids.size(), ex.getMessage());
        }
        return map;
    }

    List<Long> parseIds(String raw) {
        if (!StringUtils.hasText(raw)) {
            return Collections.emptyList();
        }
        String trimmed = raw.trim();
        Set<Long> result = new LinkedHashSet<>();
        if (trimmed.startsWith("[")) {
            try {
                JsonNode node = objectMapper.readTree(trimmed);
                if (node != null && node.isArray()) {
                    for (JsonNode item : node) {
                        Long id = tryParsePositiveLong(item.asText());
                        if (id != null) {
                            result.add(id);
                        }
                    }
                    return new ArrayList<>(result);
                }
            } catch (Exception ignored) {
                // 回退至分隔符解析
            }
        }
        String[] tokens = trimmed.replace("[", "").replace("]", "").split("[,，\\s]+");
        for (String token : tokens) {
            Long id = tryParsePositiveLong(token);
            if (id != null) {
                result.add(id);
            }
        }
        return new ArrayList<>(result);
    }

    private Long tryParsePositiveLong(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        String clean = token.trim();
        if (!clean.matches("[1-9][0-9]{0,18}")) {
            return null;
        }
        try {
            long val = Long.parseLong(clean);
            return val > 0 ? val : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
