package com.cloudflow.workflow.service.form;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.SubTableColumn;
import com.cloudflow.workflow.domain.entity.WfNodeFieldPermission;
import com.cloudflow.workflow.domain.enums.MaskRule;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.FieldPermissionVO;
import com.cloudflow.workflow.mapper.WfNodeFieldPermissionMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 服务端表单字段权限与脱敏投影裁剪服务：禁止将不可见字段或未脱敏敏感字段下发至浏览器/打印/导出/IM/OAuth2。
 */
@Service
@RequiredArgsConstructor
public class FormPermissionProjector {

    public static final String START_NODE_KEY = "__START__";

    private final WfNodeFieldPermissionMapper permissionMapper;
    private final FormSchemaValidator schemaValidator;

    /**
     * 解析指定流程版本在特定节点下的完整字段权限映射。
     */
    public Map<String, FieldPermissionVO> resolvePermissions(Long tenantId, String definitionVersionId,
                                                             String nodeKey, FormSchemaDsl schema, boolean isStartNode) {
        Map<String, FieldPermissionVO> result = new LinkedHashMap<>();
        List<FormItemDef> items = schemaValidator.flattenInputItems(schema);
        for (FormItemDef item : items) {
            if (item.getId() == null) {
                continue;
            }
            FieldPermissionVO perm = new FieldPermissionVO();
            perm.setFieldId(item.getId());
            perm.setVisible(!Boolean.TRUE.equals(item.getHidden()));
            perm.setEditable(isStartNode && !Boolean.TRUE.equals(item.getReadonly()) && !"serial-no".equalsIgnoreCase(item.getType()));
            perm.setRequired(isStartNode && Boolean.TRUE.equals(item.getRequired()));
            perm.setMaskRule(item.getDefaultMaskRule() != null ? item.getDefaultMaskRule() : MaskRule.NONE.name());
            result.put(item.getId(), perm);

            if ("sub-table".equalsIgnoreCase(item.getType()) && item.getColumns() != null) {
                for (SubTableColumn col : item.getColumns()) {
                    String colPath = item.getId() + "." + col.getId();
                    FieldPermissionVO colPerm = new FieldPermissionVO();
                    colPerm.setFieldId(colPath);
                    colPerm.setVisible(true);
                    colPerm.setEditable(isStartNode);
                    colPerm.setRequired(isStartNode && Boolean.TRUE.equals(col.getRequired()));
                    colPerm.setMaskRule(MaskRule.NONE.name());
                    result.put(colPath, colPerm);
                }
            }
        }

        if (definitionVersionId != null && nodeKey != null) {
            List<WfNodeFieldPermission> dbPerms = permissionMapper.selectByVersionAndNode(
                    tenantId, definitionVersionId, nodeKey);
            for (WfNodeFieldPermission p : dbPerms) {
                FieldPermissionVO target = result.computeIfAbsent(p.getFieldId(), key -> {
                    FieldPermissionVO vo = new FieldPermissionVO();
                    vo.setFieldId(key);
                    return vo;
                });
                target.setVisible(p.getVisibleFlag() == null || p.getVisibleFlag() == 1);
                target.setEditable(p.getEditableFlag() != null && p.getEditableFlag() == 1);
                if (p.getRequiredFlag() != null) {
                    target.setRequired(p.getRequiredFlag() == 1);
                }
                if (p.getMaskRule() != null && !p.getMaskRule().isBlank()) {
                    target.setMaskRule(p.getMaskRule());
                }
            }
        }
        return result;
    }

    /**
     * 按字段权限物理剔除不可见字段并对敏感字段执行脱敏（支持明细子表列级裁剪）。
     */
    public Map<String, Object> projectData(Map<String, Object> rawData, Map<String, FieldPermissionVO> perms) {
        Map<String, Object> output = new LinkedHashMap<>();
        if (rawData == null || rawData.isEmpty()) {
            return output;
        }
        for (Map.Entry<String, Object> entry : rawData.entrySet()) {
            String fieldId = entry.getKey();
            FieldPermissionVO perm = perms != null ? perms.get(fieldId) : null;
            if (perm != null && !perm.isVisible()) {
                continue;
            }
            Object val = entry.getValue();
            if (val instanceof List<?> rows && !rows.isEmpty() && rows.get(0) instanceof Map<?, ?>) {
                List<Map<String, Object>> projectedRows = new ArrayList<>();
                for (Object rowObj : rows) {
                    if (!(rowObj instanceof Map<?, ?> rowMap)) {
                        continue;
                    }
                    Map<String, Object> cleanRow = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> colEntry : rowMap.entrySet()) {
                        String colKey = String.valueOf(colEntry.getKey());
                        FieldPermissionVO colPerm = perms != null ? perms.get(fieldId + "." + colKey) : null;
                        if (colPerm != null && !colPerm.isVisible()) {
                            continue;
                        }
                        MaskRule rule = colPerm != null ? MaskRule.parseOrDefault(colPerm.getMaskRule()) : MaskRule.NONE;
                        cleanRow.put(colKey, rule == MaskRule.NONE ? colEntry.getValue() : rule.apply(colEntry.getValue()));
                    }
                    projectedRows.add(cleanRow);
                }
                output.put(fieldId, projectedRows);
                continue;
            }
            MaskRule rule = perm != null ? MaskRule.parseOrDefault(perm.getMaskRule()) : MaskRule.NONE;
            output.put(fieldId, rule == MaskRule.NONE ? val : rule.apply(val));
        }
        return output;
    }

    /**
     * 过滤审批/经办提交时的增量表单数据：仅允许写入当前节点标记为可编辑的字段，禁止越权篡改只读字段。
     */
    public Map<String, Object> filterWritableDelta(Map<String, Object> submittedData,
                                                   Map<String, FieldPermissionVO> perms) {
        Map<String, Object> delta = new LinkedHashMap<>();
        if (submittedData == null || submittedData.isEmpty()) {
            return delta;
        }
        for (Map.Entry<String, Object> entry : submittedData.entrySet()) {
            FieldPermissionVO perm = perms != null ? perms.get(entry.getKey()) : null;
            if (perm != null && perm.isVisible() && perm.isEditable()) {
                delta.put(entry.getKey(), entry.getValue());
            }
        }
        return delta;
    }
}
