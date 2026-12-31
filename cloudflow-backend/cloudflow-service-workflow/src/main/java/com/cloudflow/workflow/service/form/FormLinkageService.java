package com.cloudflow.workflow.service.form;

import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.dto.form.FormDtos.LinkageResolveReq;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.LinkageResolveVO;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 表单字段数据联动自动赋值安全白名单解析器（支持选人带出部门/邮箱、选部门带出负责人、选关联审批单带出预算/事由）。
 */
@Service
@RequiredArgsConstructor
public class FormLinkageService {

    private static final Set<String> USER_WHITELIST = Set.of("userId", "userName", "nickName", "deptId", "deptName", "email", "phonenumber");
    private static final Set<String> DEPT_WHITELIST = Set.of("deptId", "deptName", "leaderUserId", "leaderUserName");

    private final WorkflowDirectoryService directoryService;
    private final WfInstanceMapper instanceMapper;
    private final ObjectMapper objectMapper;

    public LinkageResolveVO resolve(Long tenantId, LinkageResolveReq req) {
        LinkageResolveVO vo = new LinkageResolveVO();
        if (req == null || req.getSourceType() == null || req.getSourceValue() == null || req.getSourceValue().isBlank()) {
            return vo;
        }
        String srcType = req.getSourceType().trim().toUpperCase(Locale.ROOT);
        Map<String, Object> available = new LinkedHashMap<>();

        if ("USER".equals(srcType)) {
            Long uid = parseLong(req.getSourceValue());
            DirectoryUserVO user = uid != null ? directoryService.getUser(tenantId, uid) : null;
            if (user != null) {
                available.put("userId", user.getUserId());
                available.put("userName", user.displayName());
                available.put("nickName", user.getNickName());
                available.put("deptId", user.getDeptId());
                available.put("deptName", user.getDeptName());
                available.put("email", user.getEmail());
                available.put("phonenumber", user.getPhonenumber());
            }
            filterWhitelist(available, req.getRequestedProps(), USER_WHITELIST, vo.getResolvedValues());
            return vo;
        }

        if ("DEPT".equals(srcType)) {
            Long deptId = parseLong(req.getSourceValue());
            DirectoryDeptVO dept = deptId != null ? directoryService.getDept(tenantId, deptId) : null;
            if (dept != null) {
                available.put("deptId", dept.getDeptId());
                available.put("deptName", dept.getDeptName());
                available.put("leaderUserId", dept.getLeaderUserId());
                if (dept.getLeaderUserId() != null) {
                    available.put("leaderUserName", directoryService.getUserDisplayName(tenantId, dept.getLeaderUserId()));
                }
            }
            filterWhitelist(available, req.getRequestedProps(), DEPT_WHITELIST, vo.getResolvedValues());
            return vo;
        }

        if ("LINKED_PROCESS".equals(srcType)) {
            WfInstance inst = instanceMapper.selectByTenantAndId(tenantId, req.getSourceValue().trim());
            if (inst != null) {
                available.put("processNo", inst.getProcessNo());
                available.put("title", inst.getTitle());
                available.put("status", inst.getStatus());
                Map<String, Object> formMap = readMap(inst.getFormDataJson());
                for (Map.Entry<String, Object> entry : formMap.entrySet()) {
                    available.put("form." + entry.getKey(), entry.getValue());
                    available.put(entry.getKey(), entry.getValue());
                }
            }
            if (req.getRequestedProps() != null && !req.getRequestedProps().isEmpty()) {
                for (String prop : req.getRequestedProps()) {
                    if (available.containsKey(prop)) {
                        vo.getResolvedValues().put(prop, available.get(prop));
                    }
                }
            } else {
                vo.getResolvedValues().putAll(available);
            }
        }
        return vo;
    }

    private void filterWhitelist(Map<String, Object> available, java.util.List<String> requested,
                                 Set<String> whitelist, Map<String, Object> out) {
        if (requested == null || requested.isEmpty()) {
            for (String key : whitelist) {
                if (available.containsKey(key)) {
                    out.put(key, available.get(key));
                }
            }
            return;
        }
        for (String prop : requested) {
            if (whitelist.contains(prop) && available.containsKey(prop)) {
                out.put(prop, available.get(prop));
            }
        }
    }

    private Long parseLong(String text) {
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ignored) {
            return Map.of();
        }
    }
}
