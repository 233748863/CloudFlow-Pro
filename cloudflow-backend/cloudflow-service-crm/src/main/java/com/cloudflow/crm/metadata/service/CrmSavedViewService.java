package com.cloudflow.crm.metadata.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.crm.metadata.constant.CrmMetadataConstants;
import com.cloudflow.crm.metadata.dto.CrmSavedViewSaveDTO;
import com.cloudflow.crm.metadata.dto.ViewColumnConfigDTO;
import com.cloudflow.crm.metadata.dto.ViewFilterConditionDTO;
import com.cloudflow.crm.metadata.dto.ViewFilterDslDTO;
import com.cloudflow.crm.metadata.dto.ViewSortConfigDTO;
import com.cloudflow.crm.metadata.entity.CrmSavedView;
import com.cloudflow.crm.metadata.mapper.CrmSavedViewMapper;
import com.cloudflow.crm.metadata.vo.CrmSavedViewVO;
import com.cloudflow.crm.metadata.vo.ViewColumnConfigVO;
import com.cloudflow.crm.metadata.vo.ViewFilterConditionVO;
import com.cloudflow.crm.metadata.vo.ViewFilterDslVO;
import com.cloudflow.crm.metadata.vo.ViewSortConfigVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * CRM 对象可保存共享多视图管理领域服务。
 */
@Service
@RequiredArgsConstructor
public class CrmSavedViewService {

    private final CrmSavedViewMapper savedViewMapper;
    private final CrmMetadataSecurityHelper securityHelper;
    private final ObjectMapper objectMapper;

    public List<CrmSavedViewVO> listVisibleViews(String objectType) {
        String normalizedObject = securityHelper.normalizeObjectType(objectType);
        securityHelper.requireObjectReadPermission(normalizedObject);
        Long tenantId = securityHelper.requireTenantId();
        Long userId = securityHelper.requireUserId();
        Long deptId = securityHelper.currentDeptId();

        List<CrmSavedView> entities = savedViewMapper.selectVisibleViews(tenantId, normalizedObject, userId, deptId);
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        List<CrmSavedViewVO> result = new ArrayList<>(entities.size());
        for (CrmSavedView entity : entities) {
            result.add(toVO(entity, userId, deptId));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public CrmSavedViewVO createView(CrmSavedViewSaveDTO dto) {
        Long tenantId = securityHelper.requireTenantId();
        Long userId = securityHelper.requireUserId();
        Long deptId = securityHelper.currentDeptId();
        String operator = securityHelper.currentUserName();

        String objectType = securityHelper.normalizeObjectType(dto.getObjectType());
        String viewName = normalizeViewName(dto.getViewName());
        String viewType = normalizeViewType(dto.getViewType());
        String groupByField = validateGroupByField(viewType, dto.getGroupByField());
        String shareScope = normalizeShareScope(dto.getShareScope());

        enforceShareScopePermission(shareScope);
        Long scopedDeptId = resolveScopedDeptId(shareScope, deptId);

        String columnsJson = serializeVisibleColumns(dto.getVisibleColumns());
        String filterDslJson = serializeFilterDsl(dto.getFilterDsl());
        String sortConfigJson = serializeSortConfig(dto.getSortConfig());
        boolean markDefault = Boolean.TRUE.equals(dto.getIsDefault());
        LocalDateTime now = LocalDateTime.now();

        if (markDefault) {
            savedViewMapper.clearDefaultByScope(tenantId, objectType, shareScope, userId, scopedDeptId, operator, now);
        }

        CrmSavedView entity = new CrmSavedView();
        entity.setTenantId(tenantId);
        entity.setObjectType(objectType);
        entity.setViewName(viewName);
        entity.setViewType(viewType);
        entity.setGroupByField(groupByField);
        entity.setVisibleColumnsJson(columnsJson);
        entity.setFilterDslJson(filterDslJson);
        entity.setSortConfigJson(sortConfigJson);
        entity.setShareScope(shareScope);
        entity.setOwnerId(userId);
        entity.setOwnerName(operator);
        entity.setDeptId(scopedDeptId);
        entity.setIsDefaultFlag(markDefault ? 1 : 0);
        entity.setSortNo(dto.getSortNo() != null ? dto.getSortNo() : 0);
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);

        savedViewMapper.insertView(entity);
        return toVO(entity, userId, deptId);
    }

    @Transactional(rollbackFor = Exception.class)
    public CrmSavedViewVO updateView(Long viewId, CrmSavedViewSaveDTO dto) {
        Long tenantId = securityHelper.requireTenantId();
        Long userId = securityHelper.requireUserId();
        Long deptId = securityHelper.currentDeptId();
        String operator = securityHelper.currentUserName();

        CrmSavedView existing = requireViewById(tenantId, viewId);
        enforceMutationPermission(existing, userId, deptId);

        if (StringUtils.hasText(dto.getObjectType())) {
            String incomingObj = securityHelper.normalizeObjectType(dto.getObjectType());
            if (!existing.getObjectType().equals(incomingObj)) {
                throw new ServiceException("不允许变更已有视图的所属对象类型", ErrorCodeConstants.BAD_REQUEST);
            }
        }

        String viewName = normalizeViewName(dto.getViewName());
        String viewType = normalizeViewType(dto.getViewType());
        String groupByField = validateGroupByField(viewType, dto.getGroupByField());
        String targetScope = StringUtils.hasText(dto.getShareScope())
                ? normalizeShareScope(dto.getShareScope())
                : existing.getShareScope();

        enforceShareScopePermission(targetScope);
        Long targetDeptId = resolveScopedDeptId(targetScope, deptId != null ? deptId : existing.getDeptId());

        String columnsJson = serializeVisibleColumns(dto.getVisibleColumns());
        String filterDslJson = serializeFilterDsl(dto.getFilterDsl());
        String sortConfigJson = serializeSortConfig(dto.getSortConfig());
        boolean markDefault = dto.getIsDefault() != null
                ? Boolean.TRUE.equals(dto.getIsDefault())
                : Integer.valueOf(1).equals(existing.getIsDefaultFlag());
        LocalDateTime now = LocalDateTime.now();

        if (markDefault) {
            savedViewMapper.clearDefaultByScope(
                    tenantId, existing.getObjectType(), targetScope, existing.getOwnerId(), targetDeptId, operator, now
            );
        }

        existing.setViewName(viewName);
        existing.setViewType(viewType);
        existing.setGroupByField(groupByField);
        existing.setVisibleColumnsJson(columnsJson);
        existing.setFilterDslJson(filterDslJson);
        existing.setSortConfigJson(sortConfigJson);
        existing.setShareScope(targetScope);
        existing.setDeptId(targetDeptId);
        existing.setIsDefaultFlag(markDefault ? 1 : 0);
        if (dto.getSortNo() != null) {
            existing.setSortNo(dto.getSortNo());
        }
        existing.setUpdateBy(operator);
        existing.setUpdateTime(now);

        savedViewMapper.updateView(existing);
        CrmSavedView reloaded = savedViewMapper.selectByTenantAndId(tenantId, viewId);
        return toVO(reloaded != null ? reloaded : existing, userId, deptId);
    }

    @Transactional(rollbackFor = Exception.class)
    public CrmSavedViewVO setDefaultView(Long viewId) {
        Long tenantId = securityHelper.requireTenantId();
        Long userId = securityHelper.requireUserId();
        Long deptId = securityHelper.currentDeptId();
        String operator = securityHelper.currentUserName();

        CrmSavedView existing = requireViewById(tenantId, viewId);
        enforceMutationPermission(existing, userId, deptId);

        LocalDateTime now = LocalDateTime.now();
        savedViewMapper.clearDefaultByScope(
                tenantId, existing.getObjectType(), existing.getShareScope(), existing.getOwnerId(), existing.getDeptId(), operator, now
        );
        savedViewMapper.markAsDefault(tenantId, viewId, operator, now);
        existing.setIsDefaultFlag(1);
        existing.setUpdateBy(operator);
        existing.setUpdateTime(now);
        return toVO(existing, userId, deptId);
    }

    @Audit(name = "删除CRM保存视图", spel = "#viewId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteView(Long viewId) {
        Long tenantId = securityHelper.requireTenantId();
        Long userId = securityHelper.requireUserId();
        Long deptId = securityHelper.currentDeptId();
        String operator = securityHelper.currentUserName();

        CrmSavedView existing = requireViewById(tenantId, viewId);
        enforceMutationPermission(existing, userId, deptId);

        savedViewMapper.softDeleteById(tenantId, viewId, operator, LocalDateTime.now());
    }

    public Long resolveDefaultViewId(List<CrmSavedViewVO> views) {
        if (views == null || views.isEmpty()) {
            return null;
        }
        Long deptDefault = null;
        Long tenantDefault = null;
        for (CrmSavedViewVO view : views) {
            if (!Boolean.TRUE.equals(view.getIsDefault())) {
                continue;
            }
            if (CrmMetadataConstants.SCOPE_PRIVATE.equals(view.getShareScope())) {
                return view.getViewId();
            }
            if (CrmMetadataConstants.SCOPE_DEPT.equals(view.getShareScope()) && deptDefault == null) {
                deptDefault = view.getViewId();
            } else if (CrmMetadataConstants.SCOPE_TENANT.equals(view.getShareScope()) && tenantDefault == null) {
                tenantDefault = view.getViewId();
            }
        }
        if (deptDefault != null) {
            return deptDefault;
        }
        return tenantDefault;
    }

    private CrmSavedView requireViewById(Long tenantId, Long viewId) {
        if (viewId == null || viewId <= 0) {
            throw new ServiceException("视图ID不合法", ErrorCodeConstants.BAD_REQUEST);
        }
        CrmSavedView existing = savedViewMapper.selectByTenantAndId(tenantId, viewId);
        if (existing == null) {
            throw new ServiceException("视图不存在", ErrorCodeConstants.NOT_FOUND);
        }
        return existing;
    }

    private void enforceShareScopePermission(String shareScope) {
        if (CrmMetadataConstants.SCOPE_DEPT.equals(shareScope)
                || CrmMetadataConstants.SCOPE_TENANT.equals(shareScope)) {
            if (!securityHelper.canShareViews()) {
                throw new ServiceException("创建或维护部门/全员共享视图需要 crm:view:share 权限", ErrorCodeConstants.FORBIDDEN);
            }
        }
    }

    private void enforceMutationPermission(CrmSavedView view, Long currentUserId, Long currentDeptId) {
        if (CrmMetadataConstants.SCOPE_PRIVATE.equals(view.getShareScope())) {
            if (view.getOwnerId() == null || !view.getOwnerId().equals(currentUserId)) {
                throw new ServiceException("个人视图仅允许创建人本人修改或删除", ErrorCodeConstants.FORBIDDEN);
            }
            return;
        }
        if (!securityHelper.canShareViews()) {
            throw new ServiceException("维护部门/全员共享视图需要 crm:view:share 权限", ErrorCodeConstants.FORBIDDEN);
        }
        if (CrmMetadataConstants.SCOPE_DEPT.equals(view.getShareScope()) && !securityHelper.isAdmin()) {
            boolean isOwner = view.getOwnerId() != null && view.getOwnerId().equals(currentUserId);
            boolean sameDept = view.getDeptId() != null && view.getDeptId().equals(currentDeptId);
            if (!isOwner && !sameDept) {
                throw new ServiceException("无权修改其他部门的共享视图", ErrorCodeConstants.FORBIDDEN);
            }
        }
    }

    private boolean canCurrentUserEdit(CrmSavedView view, Long currentUserId, Long currentDeptId) {
        if (CrmMetadataConstants.SCOPE_PRIVATE.equals(view.getShareScope())) {
            return view.getOwnerId() != null && view.getOwnerId().equals(currentUserId);
        }
        if (!securityHelper.canShareViews()) {
            return false;
        }
        if (CrmMetadataConstants.SCOPE_DEPT.equals(view.getShareScope()) && !securityHelper.isAdmin()) {
            boolean isOwner = view.getOwnerId() != null && view.getOwnerId().equals(currentUserId);
            boolean sameDept = view.getDeptId() != null && view.getDeptId().equals(currentDeptId);
            return isOwner || sameDept;
        }
        return true;
    }

    private Long resolveScopedDeptId(String shareScope, Long deptId) {
        if (CrmMetadataConstants.SCOPE_DEPT.equals(shareScope)) {
            if (deptId == null) {
                throw new ServiceException("当前用户未绑定归属部门，无法创建部门共享视图", ErrorCodeConstants.BAD_REQUEST);
            }
            return deptId;
        }
        return deptId;
    }

    private String normalizeViewName(String rawName) {
        if (!StringUtils.hasText(rawName)) {
            throw new ServiceException("视图名称不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String trimmed = rawName.trim();
        if (trimmed.length() > 128) {
            throw new ServiceException("视图名称长度不能超过128个字符", ErrorCodeConstants.BAD_REQUEST);
        }
        return trimmed;
    }

    private String normalizeViewType(String rawType) {
        if (!StringUtils.hasText(rawType)) {
            throw new ServiceException("视图展示形态不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String normalized = rawType.trim().toUpperCase(Locale.ROOT);
        if (!CrmMetadataConstants.SUPPORTED_VIEW_TYPES.contains(normalized)) {
            throw new ServiceException("不支持的视图展示形态: " + rawType, ErrorCodeConstants.BAD_REQUEST);
        }
        return normalized;
    }

    private String normalizeShareScope(String rawScope) {
        if (!StringUtils.hasText(rawScope)) {
            return CrmMetadataConstants.SCOPE_PRIVATE;
        }
        String normalized = rawScope.trim().toUpperCase(Locale.ROOT);
        if (!CrmMetadataConstants.SUPPORTED_SHARE_SCOPES.contains(normalized)) {
            throw new ServiceException("不支持的视图共享范围: " + rawScope, ErrorCodeConstants.BAD_REQUEST);
        }
        return normalized;
    }

    private String validateGroupByField(String viewType, String rawGroupBy) {
        boolean requiresGroup = CrmMetadataConstants.VIEW_KANBAN.equals(viewType)
                || CrmMetadataConstants.VIEW_GROUPED.equals(viewType);
        if (!StringUtils.hasText(rawGroupBy)) {
            if (requiresGroup) {
                throw new ServiceException("看板或分组视图必须指定分组依据字段", ErrorCodeConstants.BAD_REQUEST);
            }
            return null;
        }
        String trimmed = rawGroupBy.trim();
        if (trimmed.startsWith(CrmMetadataConstants.CUSTOM_FIELD_PREFIX)) {
            String key = trimmed.substring(CrmMetadataConstants.CUSTOM_FIELD_PREFIX.length());
            if (!CrmMetadataConstants.FIELD_KEY_PATTERN.matcher(key).matches()) {
                throw new ServiceException("分组自定义字段编码不合法: " + trimmed, ErrorCodeConstants.BAD_REQUEST);
            }
            return trimmed;
        }
        if (!CrmMetadataConstants.STANDARD_FIELD_PATTERN.matcher(trimmed).matches()) {
            throw new ServiceException("分组标准字段标识不合法: " + trimmed, ErrorCodeConstants.BAD_REQUEST);
        }
        return trimmed;
    }

    private String serializeVisibleColumns(List<ViewColumnConfigDTO> columns) {
        if (columns == null || columns.isEmpty()) {
            return null;
        }
        List<ViewColumnConfigVO> normalized = new ArrayList<>(columns.size());
        for (int i = 0; i < columns.size(); i++) {
            ViewColumnConfigDTO col = columns.get(i);
            if (col == null || !StringUtils.hasText(col.getColumnKey())) {
                throw new ServiceException("可见列配置中的列标识不能为空", ErrorCodeConstants.BAD_REQUEST);
            }
            String key = col.getColumnKey().trim();
            validateColumnKey(key);
            ViewColumnConfigVO item = new ViewColumnConfigVO();
            item.setColumnKey(key);
            item.setWidth(col.getWidth());
            item.setVisible(col.getVisible() == null || Boolean.TRUE.equals(col.getVisible()));
            item.setSortNo(col.getSortNo() != null ? col.getSortNo() : i);
            normalized.add(item);
        }
        return writeJson(normalized);
    }

    private String serializeFilterDsl(ViewFilterDslDTO dsl) {
        if (dsl == null || dsl.getConditions() == null || dsl.getConditions().isEmpty()) {
            return null;
        }
        String logic = StringUtils.hasText(dsl.getLogic())
                ? dsl.getLogic().trim().toUpperCase(Locale.ROOT)
                : CrmMetadataConstants.LOGIC_AND;
        if (!CrmMetadataConstants.LOGIC_AND.equals(logic) && !CrmMetadataConstants.LOGIC_OR.equals(logic)) {
            throw new ServiceException("筛选组合逻辑仅支持 AND 或 OR", ErrorCodeConstants.BAD_REQUEST);
        }
        List<ViewFilterConditionVO> conditions = new ArrayList<>(dsl.getConditions().size());
        for (ViewFilterConditionDTO cond : dsl.getConditions()) {
            if (cond == null || !StringUtils.hasText(cond.getFieldKey()) || !StringUtils.hasText(cond.getOperator())) {
                throw new ServiceException("筛选条件字段与操作符不能为空", ErrorCodeConstants.BAD_REQUEST);
            }
            String op = cond.getOperator().trim().toUpperCase(Locale.ROOT);
            if (!CrmMetadataConstants.SUPPORTED_OPERATORS.contains(op)) {
                throw new ServiceException("不支持的筛选操作符: " + cond.getOperator(), ErrorCodeConstants.BAD_REQUEST);
            }
            String source = StringUtils.hasText(cond.getSource())
                    ? cond.getSource().trim().toUpperCase(Locale.ROOT)
                    : CrmMetadataConstants.SOURCE_CUSTOM;
            String fieldKey = cond.getFieldKey().trim();
            if (CrmMetadataConstants.SOURCE_CUSTOM.equals(source)) {
                String cleanKey = fieldKey.startsWith(CrmMetadataConstants.CUSTOM_FIELD_PREFIX)
                        ? fieldKey.substring(CrmMetadataConstants.CUSTOM_FIELD_PREFIX.length())
                        : fieldKey;
                if (!CrmMetadataConstants.FIELD_KEY_PATTERN.matcher(cleanKey).matches()) {
                    throw new ServiceException("筛选自定义字段编码不合法: " + fieldKey, ErrorCodeConstants.BAD_REQUEST);
                }
                fieldKey = cleanKey;
            } else if (!CrmMetadataConstants.STANDARD_FIELD_PATTERN.matcher(fieldKey).matches()) {
                throw new ServiceException("筛选标准字段标识不合法: " + fieldKey, ErrorCodeConstants.BAD_REQUEST);
            }

            ViewFilterConditionVO item = new ViewFilterConditionVO();
            item.setFieldKey(fieldKey);
            item.setSource(source);
            item.setOperator(op);
            item.setValue(cond.getValue() != null ? cond.getValue().trim() : null);
            item.setValues(cond.getValues());
            conditions.add(item);
        }
        ViewFilterDslVO normalized = new ViewFilterDslVO();
        normalized.setLogic(logic);
        normalized.setConditions(conditions);
        return writeJson(normalized);
    }

    private String serializeSortConfig(ViewSortConfigDTO sortConfig) {
        if (sortConfig == null || !StringUtils.hasText(sortConfig.getField())) {
            return null;
        }
        String field = sortConfig.getField().trim();
        validateColumnKey(field);
        String direction = StringUtils.hasText(sortConfig.getDirection())
                ? sortConfig.getDirection().trim().toUpperCase(Locale.ROOT)
                : "DESC";
        if (!"ASC".equals(direction) && !"DESC".equals(direction)) {
            throw new ServiceException("排序方向仅支持 ASC 或 DESC", ErrorCodeConstants.BAD_REQUEST);
        }
        ViewSortConfigVO vo = new ViewSortConfigVO();
        vo.setField(field);
        vo.setDirection(direction);
        return writeJson(vo);
    }

    private void validateColumnKey(String key) {
        if (key.startsWith(CrmMetadataConstants.CUSTOM_FIELD_PREFIX)) {
            String customKey = key.substring(CrmMetadataConstants.CUSTOM_FIELD_PREFIX.length());
            if (!CrmMetadataConstants.FIELD_KEY_PATTERN.matcher(customKey).matches()) {
                throw new ServiceException("自定义列标识不合法: " + key, ErrorCodeConstants.BAD_REQUEST);
            }
            return;
        }
        if (!CrmMetadataConstants.STANDARD_FIELD_PATTERN.matcher(key).matches()) {
            throw new ServiceException("标准列标识不合法: " + key, ErrorCodeConstants.BAD_REQUEST);
        }
    }

    private CrmSavedViewVO toVO(CrmSavedView entity, Long currentUserId, Long currentDeptId) {
        CrmSavedViewVO vo = new CrmSavedViewVO();
        vo.setViewId(entity.getViewId());
        vo.setObjectType(entity.getObjectType());
        vo.setViewName(entity.getViewName());
        vo.setViewType(entity.getViewType());
        vo.setGroupByField(entity.getGroupByField());
        vo.setVisibleColumns(parseVisibleColumns(entity.getVisibleColumnsJson()));
        vo.setFilterDsl(parseFilterDsl(entity.getFilterDslJson()));
        vo.setSortConfig(parseSortConfig(entity.getSortConfigJson()));
        vo.setShareScope(entity.getShareScope());
        vo.setOwnerId(entity.getOwnerId());
        vo.setOwnerName(entity.getOwnerName());
        vo.setDeptId(entity.getDeptId());
        vo.setIsDefault(Integer.valueOf(1).equals(entity.getIsDefaultFlag()));
        vo.setEditable(canCurrentUserEdit(entity, currentUserId, currentDeptId));
        vo.setSortNo(entity.getSortNo());
        vo.setVersion(entity.getVersion());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private List<ViewColumnConfigVO> parseVisibleColumns(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            List<ViewColumnConfigVO> parsed = objectMapper.readValue(
                    json,
                    new TypeReference<List<ViewColumnConfigVO>>() {
                    }
            );
            return parsed != null ? parsed : Collections.emptyList();
        } catch (JsonProcessingException ex) {
            return Collections.emptyList();
        }
    }

    private ViewFilterDslVO parseFilterDsl(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, ViewFilterDslVO.class);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private ViewSortConfigVO parseSortConfig(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, ViewSortConfigVO.class);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new ServiceException("视图配置序列化失败", ErrorCodeConstants.INTERNAL_SERVER_ERROR, ex);
        }
    }
}
