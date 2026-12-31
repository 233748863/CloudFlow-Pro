package com.cloudflow.workflow.service.launch;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfInstanceLink;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.LinkedInstanceSummaryVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfInstanceLinkMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * 关联审批单与防重独占引用服务（支撑 linked-process 控件独占锁防重复报销与双向穿透查询）。
 */
@Service
@RequiredArgsConstructor
public class InstanceLinkService {

    private final WfInstanceLinkMapper linkMapper;
    private final WfInstanceMapper instanceMapper;
    private final FormSchemaValidator schemaValidator;

    public void createLinksForStart(WfInstance source, FormSchemaDsl schema, Map<String, Object> formData) {
        if (source == null || schema == null || formData == null) {
            return;
        }
        List<FormItemDef> items = schemaValidator.flattenInputItems(schema);
        for (FormItemDef item : items) {
            if (!"linked-process".equalsIgnoreCase(item.getType()) || item.getId() == null) {
                continue;
            }
            Object raw = formData.get(item.getId());
            Set<String> targetIds = extractStringIds(raw);
            boolean exclusive = Boolean.TRUE.equals(item.getExclusiveLock());

            for (String targetId : targetIds) {
                WfInstance target = instanceMapper.selectByTenantAndId(source.getTenantId(), targetId);
                if (target == null) {
                    throw WorkflowException.validationError("关联的前置审批单不存在: " + targetId);
                }
                if (item.getAllowedStatuses() != null && !item.getAllowedStatuses().isEmpty()
                        && !item.getAllowedStatuses().contains(target.getStatus())) {
                    throw WorkflowException.validationError("关联单据「" + target.getTitle() + "」当前状态不允许被引用");
                }
                WfInstanceLink link = new WfInstanceLink();
                link.setTenantId(source.getTenantId());
                link.setSourceInstanceId(source.getInstanceId());
                link.setSourceProcessKey(source.getProcessKey());
                link.setSourceFieldId(item.getId());
                link.setTargetInstanceId(target.getInstanceId());
                link.setTargetProcessKey(target.getProcessKey());
                link.setExclusiveLockFlag(exclusive ? 1 : 0);
                link.setExclusiveLockKey(exclusive ? (target.getInstanceId() + ":" + source.getProcessKey()) : null);
                link.setStatus("ACTIVE");
                link.setCreateTime(LocalDateTime.now());
                link.setUpdateTime(LocalDateTime.now());
                try {
                    linkMapper.insert(link);
                } catch (DuplicateKeyException ex) {
                    throw WorkflowException.exclusiveLinkConflict(
                            "关联单据「" + target.getTitle() + "（" + target.getProcessNo() + "）」已被其他有效申请占用，禁止重复引用");
                }
            }
        }
    }

    public List<LinkedInstanceSummaryVO> listBidirectionalLinks(Long tenantId, String instanceId) {
        List<LinkedInstanceSummaryVO> result = new ArrayList<>();
        for (WfInstanceLink out : linkMapper.selectBySourceInstance(tenantId, instanceId)) {
            WfInstance target = instanceMapper.selectByTenantAndId(tenantId, out.getTargetInstanceId());
            if (target != null) {
                result.add(toSummary("OUTGOING", out.getSourceFieldId(), target, out.getExclusiveLockFlag() == 1));
            }
        }
        for (WfInstanceLink in : linkMapper.selectByTargetInstance(tenantId, instanceId)) {
            WfInstance src = instanceMapper.selectByTenantAndId(tenantId, in.getSourceInstanceId());
            if (src != null) {
                result.add(toSummary("INCOMING", in.getSourceFieldId(), src, in.getExclusiveLockFlag() == 1));
            }
        }
        return result;
    }

    private LinkedInstanceSummaryVO toSummary(String direction, String fieldId, WfInstance inst, boolean locked) {
        LinkedInstanceSummaryVO vo = new LinkedInstanceSummaryVO();
        vo.setDirection(direction);
        vo.setFieldId(fieldId);
        vo.setInstanceId(inst.getInstanceId());
        vo.setProcessNo(inst.getProcessNo());
        vo.setProcessName(inst.getProcessName());
        vo.setTitle(inst.getTitle());
        vo.setStatus(inst.getStatus());
        vo.setExclusiveLocked(locked);
        return vo;
    }

    private Set<String> extractStringIds(Object raw) {
        Set<String> set = new LinkedHashSet<>();
        if (raw == null) {
            return set;
        }
        if (raw instanceof Collection<?> col) {
            for (Object o : col) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    set.add(String.valueOf(o).trim());
                }
            }
        } else {
            for (String s : String.valueOf(raw).split(",")) {
                if (!s.isBlank()) {
                    set.add(s.trim());
                }
            }
        }
        return set;
    }
}
