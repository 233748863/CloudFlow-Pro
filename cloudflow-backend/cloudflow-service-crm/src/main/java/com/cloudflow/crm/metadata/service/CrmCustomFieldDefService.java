package com.cloudflow.crm.metadata.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.crm.metadata.constant.CrmMetadataConstants;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldDefSaveDTO;
import com.cloudflow.crm.metadata.dto.CustomFieldOptionDTO;
import com.cloudflow.crm.metadata.entity.CrmCustomFieldDef;
import com.cloudflow.crm.metadata.mapper.CrmCustomFieldDefMapper;
import com.cloudflow.crm.metadata.mapper.CrmCustomFieldValueMapper;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldDefVO;
import com.cloudflow.crm.metadata.vo.CustomFieldOptionVO;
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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * CRM 对象自定义字段元数据管理领域服务。
 */
@Service
@RequiredArgsConstructor
public class CrmCustomFieldDefService {

    private static final int MAX_OPTIONS_PER_FIELD = 100;

    private final CrmCustomFieldDefMapper fieldDefMapper;
    private final CrmCustomFieldValueMapper fieldValueMapper;
    private final CrmMetadataSecurityHelper securityHelper;
    private final ObjectMapper objectMapper;

    public List<CrmCustomFieldDefVO> listFields(String objectType, boolean includeDisabled) {
        String normalizedObjectType = securityHelper.normalizeObjectType(objectType);
        securityHelper.requireObjectReadPermission(normalizedObjectType);
        Long tenantId = securityHelper.requireTenantId();
        List<CrmCustomFieldDef> entities = fieldDefMapper.selectListByObject(tenantId, normalizedObjectType, includeDisabled);
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        List<CrmCustomFieldDefVO> result = new ArrayList<>(entities.size());
        for (CrmCustomFieldDef entity : entities) {
            result.add(toVO(entity));
        }
        return result;
    }

    public List<CrmCustomFieldDef> listActiveEntities(Long tenantId, String objectType) {
        List<CrmCustomFieldDef> entities = fieldDefMapper.selectListByObject(tenantId, objectType, false);
        return entities != null ? entities : Collections.emptyList();
    }

    @Transactional(rollbackFor = Exception.class)
    public CrmCustomFieldDefVO createField(CrmCustomFieldDefSaveDTO dto) {
        Long tenantId = securityHelper.requireTenantId();
        String operator = securityHelper.currentUserName();
        String objectType = securityHelper.normalizeObjectType(dto.getObjectType());
        String fieldKey = normalizeAndValidateFieldKey(dto.getFieldKey());
        String fieldType = normalizeAndValidateFieldType(dto.getFieldType());
        String fieldLabel = normalizeLabel(dto.getFieldLabel());
        String targetStatus = normalizeStatus(dto.getStatus(), CrmMetadataConstants.STATUS_ACTIVE);

        CrmCustomFieldDef existing = fieldDefMapper.selectByTenantObjectAndKey(tenantId, objectType, fieldKey);
        if (existing != null) {
            throw new ServiceException("该对象下已存在相同字段编码: " + fieldKey, ErrorCodeConstants.CONFLICT);
        }

        if (CrmMetadataConstants.STATUS_ACTIVE.equals(targetStatus)) {
            enforceActiveFieldLimit(tenantId, objectType);
        }

        String optionsJson = serializeOptionsIfRequired(fieldType, dto.getOptions());
        LocalDateTime now = LocalDateTime.now();

        CrmCustomFieldDef entity = new CrmCustomFieldDef();
        entity.setTenantId(tenantId);
        entity.setObjectType(objectType);
        entity.setFieldKey(fieldKey);
        entity.setFieldLabel(fieldLabel);
        entity.setFieldType(fieldType);
        entity.setGroupName(StringUtils.hasText(dto.getGroupName()) ? dto.getGroupName().trim() : "扩展信息");
        entity.setOptionsJson(optionsJson);
        entity.setDefaultValue(trimToNull(dto.getDefaultValue()));
        entity.setPlaceholder(dto.getPlaceholder() != null ? dto.getPlaceholder().trim() : "");
        entity.setRequiredFlag(Boolean.TRUE.equals(dto.getRequiredFlag()) ? 1 : 0);
        entity.setFilterableFlag(dto.getFilterableFlag() == null || Boolean.TRUE.equals(dto.getFilterableFlag()) ? 1 : 0);
        entity.setDefaultVisibleFlag(Boolean.TRUE.equals(dto.getDefaultVisibleFlag()) ? 1 : 0);
        entity.setSortNo(dto.getSortNo() != null ? dto.getSortNo() : 0);
        entity.setStatus(targetStatus);
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);

        fieldDefMapper.insertDef(entity);
        return toVO(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public CrmCustomFieldDefVO updateField(Long fieldId, CrmCustomFieldDefSaveDTO dto) {
        Long tenantId = securityHelper.requireTenantId();
        String operator = securityHelper.currentUserName();
        CrmCustomFieldDef existing = requireFieldById(tenantId, fieldId);

        if (StringUtils.hasText(dto.getObjectType())) {
            String incomingObj = securityHelper.normalizeObjectType(dto.getObjectType());
            if (!existing.getObjectType().equals(incomingObj)) {
                throw new ServiceException("不允许修改已有字段的所属对象类型", ErrorCodeConstants.BAD_REQUEST);
            }
        }
        if (StringUtils.hasText(dto.getFieldKey())) {
            String incomingKey = normalizeAndValidateFieldKey(dto.getFieldKey());
            if (!existing.getFieldKey().equals(incomingKey)) {
                throw new ServiceException("不允许修改已有字段的字段编码", ErrorCodeConstants.BAD_REQUEST);
            }
        }
        if (StringUtils.hasText(dto.getFieldType())) {
            String incomingType = normalizeAndValidateFieldType(dto.getFieldType());
            if (!existing.getFieldType().equals(incomingType)) {
                throw new ServiceException("不允许修改已有字段的数据类型", ErrorCodeConstants.BAD_REQUEST);
            }
        }

        String fieldLabel = normalizeLabel(dto.getFieldLabel());
        String targetStatus = normalizeStatus(dto.getStatus(), existing.getStatus());
        if (CrmMetadataConstants.STATUS_ACTIVE.equals(targetStatus)
                && !CrmMetadataConstants.STATUS_ACTIVE.equals(existing.getStatus())) {
            enforceActiveFieldLimit(tenantId, existing.getObjectType());
        }

        String optionsJson = serializeOptionsIfRequired(existing.getFieldType(), dto.getOptions());
        LocalDateTime now = LocalDateTime.now();

        existing.setFieldLabel(fieldLabel);
        existing.setGroupName(StringUtils.hasText(dto.getGroupName()) ? dto.getGroupName().trim() : "扩展信息");
        existing.setOptionsJson(optionsJson);
        existing.setDefaultValue(trimToNull(dto.getDefaultValue()));
        existing.setPlaceholder(dto.getPlaceholder() != null ? dto.getPlaceholder().trim() : "");
        existing.setRequiredFlag(Boolean.TRUE.equals(dto.getRequiredFlag()) ? 1 : 0);
        existing.setFilterableFlag(dto.getFilterableFlag() == null || Boolean.TRUE.equals(dto.getFilterableFlag()) ? 1 : 0);
        existing.setDefaultVisibleFlag(Boolean.TRUE.equals(dto.getDefaultVisibleFlag()) ? 1 : 0);
        existing.setSortNo(dto.getSortNo() != null ? dto.getSortNo() : 0);
        existing.setStatus(targetStatus);
        existing.setUpdateBy(operator);
        existing.setUpdateTime(now);

        fieldDefMapper.updateDef(existing);
        CrmCustomFieldDef updated = fieldDefMapper.selectByTenantAndId(tenantId, fieldId);
        return toVO(updated != null ? updated : existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public CrmCustomFieldDefVO updateFieldStatus(Long fieldId, String rawStatus) {
        Long tenantId = securityHelper.requireTenantId();
        String operator = securityHelper.currentUserName();
        CrmCustomFieldDef existing = requireFieldById(tenantId, fieldId);
        String targetStatus = normalizeStatus(rawStatus, null);
        if (targetStatus == null) {
            throw new ServiceException("字段状态不能为空", ErrorCodeConstants.BAD_REQUEST);
        }

        if (CrmMetadataConstants.STATUS_ACTIVE.equals(targetStatus)
                && !CrmMetadataConstants.STATUS_ACTIVE.equals(existing.getStatus())) {
            enforceActiveFieldLimit(tenantId, existing.getObjectType());
        }

        LocalDateTime now = LocalDateTime.now();
        fieldDefMapper.updateStatus(tenantId, fieldId, targetStatus, operator, now);
        existing.setStatus(targetStatus);
        existing.setUpdateBy(operator);
        existing.setUpdateTime(now);
        return toVO(existing);
    }

    @Audit(name = "删除CRM自定义字段定义", spel = "#fieldId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteField(Long fieldId) {
        Long tenantId = securityHelper.requireTenantId();
        String operator = securityHelper.currentUserName();
        CrmCustomFieldDef existing = requireFieldById(tenantId, fieldId);
        LocalDateTime now = LocalDateTime.now();

        // 清理同键名历史逻辑删除残留记录，避免唯一索引 (tenant_id, object_type, field_key, deleted) 冲突
        fieldDefMapper.deleteTombstoneByKey(tenantId, existing.getObjectType(), existing.getFieldKey());
        fieldDefMapper.softDeleteById(tenantId, fieldId, operator, now);
        fieldValueMapper.softDeleteByFieldId(tenantId, fieldId, operator, now);
    }

    public List<CustomFieldOptionVO> parseOptions(String optionsJson) {
        if (!StringUtils.hasText(optionsJson)) {
            return Collections.emptyList();
        }
        try {
            List<CustomFieldOptionVO> parsed = objectMapper.readValue(
                    optionsJson,
                    new TypeReference<List<CustomFieldOptionVO>>() {
                    }
            );
            return parsed != null ? parsed : Collections.emptyList();
        } catch (JsonProcessingException ex) {
            return Collections.emptyList();
        }
    }

    public CrmCustomFieldDefVO toVO(CrmCustomFieldDef entity) {
        CrmCustomFieldDefVO vo = new CrmCustomFieldDefVO();
        vo.setFieldId(entity.getFieldId());
        vo.setObjectType(entity.getObjectType());
        vo.setFieldKey(entity.getFieldKey());
        vo.setFieldLabel(entity.getFieldLabel());
        vo.setFieldType(entity.getFieldType());
        vo.setGroupName(entity.getGroupName());
        vo.setOptions(parseOptions(entity.getOptionsJson()));
        vo.setDefaultValue(entity.getDefaultValue());
        vo.setPlaceholder(entity.getPlaceholder());
        vo.setRequiredFlag(Integer.valueOf(1).equals(entity.getRequiredFlag()));
        vo.setFilterableFlag(Integer.valueOf(1).equals(entity.getFilterableFlag()));
        vo.setDefaultVisibleFlag(Integer.valueOf(1).equals(entity.getDefaultVisibleFlag()));
        vo.setSortNo(entity.getSortNo());
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private CrmCustomFieldDef requireFieldById(Long tenantId, Long fieldId) {
        if (fieldId == null || fieldId <= 0) {
            throw new ServiceException("自定义字段ID不合法", ErrorCodeConstants.BAD_REQUEST);
        }
        CrmCustomFieldDef existing = fieldDefMapper.selectByTenantAndId(tenantId, fieldId);
        if (existing == null) {
            throw new ServiceException("自定义字段不存在", ErrorCodeConstants.NOT_FOUND);
        }
        return existing;
    }

    private void enforceActiveFieldLimit(Long tenantId, String objectType) {
        int activeCount = fieldDefMapper.countActiveByTenantAndObject(tenantId, objectType);
        if (activeCount >= CrmMetadataConstants.MAX_ACTIVE_FIELDS_PER_OBJECT) {
            throw new ServiceException(
                    "单对象有效自定义字段数量已达上限（" + CrmMetadataConstants.MAX_ACTIVE_FIELDS_PER_OBJECT + "个）",
                    ErrorCodeConstants.BAD_REQUEST
            );
        }
    }

    private String normalizeAndValidateFieldKey(String rawKey) {
        if (!StringUtils.hasText(rawKey)) {
            throw new ServiceException("字段编码不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String trimmed = rawKey.trim();
        if (!CrmMetadataConstants.FIELD_KEY_PATTERN.matcher(trimmed).matches()) {
            throw new ServiceException(
                    "字段编码格式不合法，须匹配 ^[a-z][a-z0-9_]{1,31}$",
                    ErrorCodeConstants.BAD_REQUEST
            );
        }
        return trimmed;
    }

    private String normalizeAndValidateFieldType(String rawType) {
        if (!StringUtils.hasText(rawType)) {
            throw new ServiceException("字段数据类型不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String normalized = rawType.trim().toUpperCase(Locale.ROOT);
        if (!CrmMetadataConstants.SUPPORTED_FIELD_TYPES.contains(normalized)) {
            throw new ServiceException("不支持的自定义字段类型: " + rawType, ErrorCodeConstants.BAD_REQUEST);
        }
        return normalized;
    }

    private String normalizeLabel(String rawLabel) {
        if (!StringUtils.hasText(rawLabel)) {
            throw new ServiceException("字段显示名不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String trimmed = rawLabel.trim();
        if (trimmed.length() > 128) {
            throw new ServiceException("字段显示名长度不能超过128个字符", ErrorCodeConstants.BAD_REQUEST);
        }
        return trimmed;
    }

    private String normalizeStatus(String rawStatus, String defaultStatus) {
        if (!StringUtils.hasText(rawStatus)) {
            return defaultStatus;
        }
        String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        if (!CrmMetadataConstants.SUPPORTED_STATUSES.contains(normalized)) {
            throw new ServiceException("不支持的字段状态: " + rawStatus, ErrorCodeConstants.BAD_REQUEST);
        }
        return normalized;
    }

    private String serializeOptionsIfRequired(String fieldType, List<CustomFieldOptionDTO> options) {
        boolean isSelectType = CrmMetadataConstants.TYPE_SELECT.equals(fieldType)
                || CrmMetadataConstants.TYPE_MULTI_SELECT.equals(fieldType);
        if (!isSelectType) {
            return null;
        }
        if (options == null || options.isEmpty()) {
            throw new ServiceException("单选/多选字段必须至少配置一个枚举选项", ErrorCodeConstants.BAD_REQUEST);
        }
        if (options.size() > MAX_OPTIONS_PER_FIELD) {
            throw new ServiceException("单个枚举字段选项数量不能超过" + MAX_OPTIONS_PER_FIELD + "个", ErrorCodeConstants.BAD_REQUEST);
        }

        List<CustomFieldOptionVO> normalizedList = new ArrayList<>(options.size());
        Set<String> seenValues = new HashSet<>();
        for (CustomFieldOptionDTO opt : options) {
            if (opt == null || !StringUtils.hasText(opt.getValue()) || !StringUtils.hasText(opt.getLabel())) {
                throw new ServiceException("枚举选项的 value 和 label 不能为空", ErrorCodeConstants.BAD_REQUEST);
            }
            String val = opt.getValue().trim();
            String label = opt.getLabel().trim();
            if (!seenValues.add(val)) {
                throw new ServiceException("枚举选项存在重复编码: " + val, ErrorCodeConstants.BAD_REQUEST);
            }
            CustomFieldOptionVO item = new CustomFieldOptionVO();
            item.setValue(val);
            item.setLabel(label);
            item.setColor(trimToNull(opt.getColor()));
            normalizedList.add(item);
        }
        try {
            return objectMapper.writeValueAsString(normalizedList);
        } catch (JsonProcessingException ex) {
            throw new ServiceException("枚举选项序列化失败", ErrorCodeConstants.INTERNAL_SERVER_ERROR, ex);
        }
    }

    private String trimToNull(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        return raw.trim();
    }
}
