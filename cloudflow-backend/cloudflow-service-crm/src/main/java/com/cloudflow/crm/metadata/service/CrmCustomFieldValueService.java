package com.cloudflow.crm.metadata.service;

import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.crm.metadata.constant.CrmMetadataConstants;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldFilterQueryDTO;
import com.cloudflow.crm.metadata.dto.CrmRecordFieldValuesSaveDTO;
import com.cloudflow.crm.metadata.dto.CustomFieldIndexFilterParam;
import com.cloudflow.crm.metadata.dto.CustomFieldValueItemDTO;
import com.cloudflow.crm.metadata.dto.UserRefSnapshotPayload;
import com.cloudflow.crm.metadata.dto.ViewFilterConditionDTO;
import com.cloudflow.crm.metadata.entity.CrmCustomFieldDef;
import com.cloudflow.crm.metadata.entity.CrmCustomFieldValue;
import com.cloudflow.crm.metadata.mapper.CrmCustomFieldValueMapper;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldFilterResultVO;
import com.cloudflow.crm.metadata.vo.CrmRecordFieldMatrixVO;
import com.cloudflow.crm.metadata.vo.CrmRecordFieldValuesVO;
import com.cloudflow.crm.metadata.vo.CustomFieldOptionVO;
import com.cloudflow.crm.metadata.vo.CustomFieldValueItemVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * CRM 自定义字段强类型索引投影值读写与白名单索引查询服务。
 */
@Service
@RequiredArgsConstructor
public class CrmCustomFieldValueService {

    private static final int MAX_TEXT_LENGTH = 500;
    private static final int MAX_TEXTAREA_LENGTH = 10000;
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter ISO_DATE_TIME_FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final DateTimeFormatter DATE_ONLY_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final CrmCustomFieldDefService fieldDefService;
    private final CrmCustomFieldValueMapper fieldValueMapper;
    private final CrmMetadataSecurityHelper securityHelper;
    private final ObjectMapper objectMapper;

    public CrmRecordFieldValuesVO getRecordValues(String objectType, Long recordId) {
        String normalizedObject = securityHelper.normalizeObjectType(objectType);
        securityHelper.requireObjectReadPermission(normalizedObject);
        validateRecordId(recordId);
        Long tenantId = securityHelper.requireTenantId();

        List<CrmCustomFieldDef> activeDefs = fieldDefService.listActiveEntities(tenantId, normalizedObject);
        List<CrmCustomFieldValue> storedValues = fieldValueMapper.selectByRecord(tenantId, normalizedObject, recordId);
        return assembleRecordValuesVO(normalizedObject, recordId, activeDefs, storedValues);
    }

    public CrmRecordFieldMatrixVO batchGetRecordValues(String objectType, List<Long> recordIds) {
        String normalizedObject = securityHelper.normalizeObjectType(objectType);
        securityHelper.requireObjectReadPermission(normalizedObject);
        Long tenantId = securityHelper.requireTenantId();

        CrmRecordFieldMatrixVO matrix = new CrmRecordFieldMatrixVO();
        matrix.setObjectType(normalizedObject);

        if (recordIds == null || recordIds.isEmpty()) {
            matrix.setRecords(Collections.emptyList());
            return matrix;
        }
        Set<Long> uniqueIds = new LinkedHashSet<>();
        for (Long id : recordIds) {
            if (id != null && id > 0) {
                uniqueIds.add(id);
            }
        }
        if (uniqueIds.isEmpty()) {
            matrix.setRecords(Collections.emptyList());
            return matrix;
        }
        if (uniqueIds.size() > CrmMetadataConstants.MAX_BATCH_RECORD_IDS) {
            throw new ServiceException(
                    "单次批量读取记录数不能超过" + CrmMetadataConstants.MAX_BATCH_RECORD_IDS + "条",
                    ErrorCodeConstants.BAD_REQUEST
            );
        }

        List<Long> idList = new ArrayList<>(uniqueIds);
        List<CrmCustomFieldDef> activeDefs = fieldDefService.listActiveEntities(tenantId, normalizedObject);
        List<CrmCustomFieldValue> allValues = fieldValueMapper.selectByRecordIds(tenantId, normalizedObject, idList);

        Map<Long, List<CrmCustomFieldValue>> valuesByRecord = new HashMap<>();
        if (allValues != null) {
            for (CrmCustomFieldValue val : allValues) {
                valuesByRecord.computeIfAbsent(val.getRecordId(), key -> new ArrayList<>()).add(val);
            }
        }

        List<CrmRecordFieldValuesVO> records = new ArrayList<>(idList.size());
        for (Long recordId : idList) {
            List<CrmCustomFieldValue> recVals = valuesByRecord.getOrDefault(recordId, Collections.emptyList());
            records.add(assembleRecordValuesVO(normalizedObject, recordId, activeDefs, recVals));
        }
        matrix.setRecords(records);
        return matrix;
    }

    @Transactional(rollbackFor = Exception.class)
    public CrmRecordFieldValuesVO saveRecordValues(String objectType, CrmRecordFieldValuesSaveDTO dto) {
        String normalizedObject = securityHelper.normalizeObjectType(objectType);
        securityHelper.requireObjectWritePermission(normalizedObject);
        validateRecordId(dto.getRecordId());
        Long tenantId = securityHelper.requireTenantId();
        String operator = securityHelper.currentUserName();

        List<CrmCustomFieldDef> activeDefs = fieldDefService.listActiveEntities(tenantId, normalizedObject);
        Map<String, CrmCustomFieldDef> defByKey = new LinkedHashMap<>();
        for (CrmCustomFieldDef def : activeDefs) {
            defByKey.put(def.getFieldKey(), def);
        }

        List<CustomFieldValueItemDTO> submittedList = dto.getValues() != null ? dto.getValues() : Collections.emptyList();
        Map<String, CustomFieldValueItemDTO> submittedByKey = new LinkedHashMap<>();
        for (CustomFieldValueItemDTO item : submittedList) {
            if (item == null || !StringUtils.hasText(item.getFieldKey())) {
                throw new ServiceException("自定义字段编码不能为空", ErrorCodeConstants.BAD_REQUEST);
            }
            String key = item.getFieldKey().trim();
            if (!defByKey.containsKey(key)) {
                throw new ServiceException("字段不存在或已停用: " + key, ErrorCodeConstants.BAD_REQUEST);
            }
            if (submittedByKey.containsKey(key)) {
                throw new ServiceException("重复提交字段编码: " + key, ErrorCodeConstants.BAD_REQUEST);
            }
            submittedByKey.put(key, item);
        }

        boolean partialUpdate = Boolean.TRUE.equals(dto.getPartialUpdate());
        LocalDateTime now = LocalDateTime.now();

        for (CrmCustomFieldDef def : activeDefs) {
            boolean submitted = submittedByKey.containsKey(def.getFieldKey());
            if (!submitted) {
                if (!partialUpdate && Integer.valueOf(1).equals(def.getRequiredFlag())) {
                    throw new ServiceException("必填自定义字段不能为空: " + def.getFieldLabel(), ErrorCodeConstants.BAD_REQUEST);
                }
                continue;
            }
            CustomFieldValueItemDTO item = submittedByKey.get(def.getFieldKey());
            CrmCustomFieldValue projected = buildProjectedEntity(tenantId, normalizedObject, dto.getRecordId(), def, item, operator, now);
            if (projected == null) {
                if (Integer.valueOf(1).equals(def.getRequiredFlag())) {
                    throw new ServiceException("必填自定义字段不能为空: " + def.getFieldLabel(), ErrorCodeConstants.BAD_REQUEST);
                }
                fieldValueMapper.softDeleteByRecordAndField(
                        tenantId, normalizedObject, dto.getRecordId(), def.getFieldId(), operator, now
                );
            } else {
                fieldValueMapper.upsertValue(projected);
            }
        }

        List<CrmCustomFieldValue> storedValues = fieldValueMapper.selectByRecord(tenantId, normalizedObject, dto.getRecordId());
        return assembleRecordValuesVO(normalizedObject, dto.getRecordId(), activeDefs, storedValues);
    }

    public CrmCustomFieldFilterResultVO filterRecordIds(String objectType, CrmCustomFieldFilterQueryDTO query) {
        String normalizedObject = securityHelper.normalizeObjectType(objectType);
        securityHelper.requireObjectReadPermission(normalizedObject);
        Long tenantId = securityHelper.requireTenantId();

        CrmCustomFieldFilterResultVO result = new CrmCustomFieldFilterResultVO();
        result.setObjectType(normalizedObject);

        List<ViewFilterConditionDTO> rawConditions = query != null && query.getConditions() != null
                ? query.getConditions() : Collections.emptyList();
        List<ViewFilterConditionDTO> customConditions = new ArrayList<>();
        for (ViewFilterConditionDTO cond : rawConditions) {
            if (cond == null) {
                continue;
            }
            String source = StringUtils.hasText(cond.getSource())
                    ? cond.getSource().trim().toUpperCase(Locale.ROOT)
                    : CrmMetadataConstants.SOURCE_CUSTOM;
            if (CrmMetadataConstants.SOURCE_CUSTOM.equals(source)) {
                customConditions.add(cond);
            }
        }

        if (customConditions.isEmpty()) {
            result.setFilterApplied(Boolean.FALSE);
            result.setMatchedRecordIds(Collections.emptyList());
            result.setTotalMatched(0);
            return result;
        }

        String logic = normalizeLogic(query != null ? query.getLogic() : null);
        List<Long> initialCandidates = sanitizeCandidateIds(query != null ? query.getCandidateRecordIds() : null);

        List<CrmCustomFieldDef> activeDefs = fieldDefService.listActiveEntities(tenantId, normalizedObject);
        Map<String, CrmCustomFieldDef> defByKey = new HashMap<>();
        for (CrmCustomFieldDef def : activeDefs) {
            defByKey.put(def.getFieldKey(), def);
        }

        List<CustomFieldIndexFilterParam> positiveParams = new ArrayList<>();
        List<CustomFieldIndexFilterParam> negativeParams = new ArrayList<>();
        for (ViewFilterConditionDTO cond : customConditions) {
            CustomFieldIndexFilterParam param = buildIndexFilterParam(cond, defByKey);
            if (isNegativeOperator(param.getOperator())) {
                negativeParams.add(param);
            } else {
                positiveParams.add(param);
            }
        }

        List<Long> matchedIds;
        if (CrmMetadataConstants.LOGIC_AND.equals(logic)) {
            matchedIds = evaluateAndConditions(tenantId, normalizedObject, positiveParams, negativeParams, initialCandidates);
        } else {
            matchedIds = evaluateOrConditions(tenantId, normalizedObject, positiveParams, negativeParams, initialCandidates);
        }

        result.setFilterApplied(Boolean.TRUE);
        result.setMatchedRecordIds(matchedIds);
        result.setTotalMatched(matchedIds.size());
        return result;
    }

    private List<Long> evaluateAndConditions(Long tenantId,
                                             String objectType,
                                             List<CustomFieldIndexFilterParam> positiveParams,
                                             List<CustomFieldIndexFilterParam> negativeParams,
                                             List<Long> initialCandidates) {
        List<Long> currentCandidates = initialCandidates;
        boolean hasEvaluated = false;

        for (CustomFieldIndexFilterParam param : positiveParams) {
            List<Long> hits = fieldValueMapper.selectRecordIdsByPositiveCondition(
                    tenantId, objectType, param, currentCandidates
            );
            if (hits == null || hits.isEmpty()) {
                return Collections.emptyList();
            }
            currentCandidates = deduplicateLongs(hits);
            hasEvaluated = true;
        }

        for (CustomFieldIndexFilterParam param : negativeParams) {
            List<Long> hits = fieldValueMapper.selectRecordIdsByNegativeCondition(
                    tenantId, objectType, param, currentCandidates
            );
            if (hits == null || hits.isEmpty()) {
                return Collections.emptyList();
            }
            currentCandidates = deduplicateLongs(hits);
            hasEvaluated = true;
        }

        return hasEvaluated && currentCandidates != null ? currentCandidates : Collections.emptyList();
    }

    private List<Long> evaluateOrConditions(Long tenantId,
                                            String objectType,
                                            List<CustomFieldIndexFilterParam> positiveParams,
                                            List<CustomFieldIndexFilterParam> negativeParams,
                                            List<Long> initialCandidates) {
        Set<Long> union = new LinkedHashSet<>();
        for (CustomFieldIndexFilterParam param : positiveParams) {
            List<Long> hits = fieldValueMapper.selectRecordIdsByPositiveCondition(
                    tenantId, objectType, param, initialCandidates
            );
            if (hits != null) {
                union.addAll(hits);
            }
        }
        for (CustomFieldIndexFilterParam param : negativeParams) {
            List<Long> hits = fieldValueMapper.selectRecordIdsByNegativeCondition(
                    tenantId, objectType, param, initialCandidates
            );
            if (hits != null) {
                union.addAll(hits);
            }
        }
        return new ArrayList<>(union);
    }

    private CustomFieldIndexFilterParam buildIndexFilterParam(ViewFilterConditionDTO cond,
                                                              Map<String, CrmCustomFieldDef> defByKey) {
        if (!StringUtils.hasText(cond.getFieldKey())) {
            throw new ServiceException("筛选条件字段编码不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String rawKey = cond.getFieldKey().trim();
        if (rawKey.startsWith(CrmMetadataConstants.CUSTOM_FIELD_PREFIX)) {
            rawKey = rawKey.substring(CrmMetadataConstants.CUSTOM_FIELD_PREFIX.length());
        }
        if (!CrmMetadataConstants.FIELD_KEY_PATTERN.matcher(rawKey).matches()) {
            throw new ServiceException("筛选字段编码不合法: " + cond.getFieldKey(), ErrorCodeConstants.BAD_REQUEST);
        }

        CrmCustomFieldDef def = defByKey.get(rawKey);
        if (def == null) {
            throw new ServiceException("筛选字段不存在或已停用: " + rawKey, ErrorCodeConstants.BAD_REQUEST);
        }
        if (!Integer.valueOf(1).equals(def.getFilterableFlag())) {
            throw new ServiceException("字段未开启筛选支持: " + def.getFieldLabel(), ErrorCodeConstants.BAD_REQUEST);
        }

        String operator = normalizeOperator(cond.getOperator());
        String fieldType = def.getFieldType();
        validateOperatorForFieldType(fieldType, operator, def.getFieldLabel());

        CustomFieldIndexFilterParam param = new CustomFieldIndexFilterParam();
        param.setFieldId(def.getFieldId());
        param.setOperator(operator);
        param.setValueColumn(resolveValueColumn(fieldType));
        param.setMultiSelect(CrmMetadataConstants.TYPE_MULTI_SELECT.equals(fieldType));

        if (CrmMetadataConstants.OP_IS_EMPTY.equals(operator)) {
            return param;
        }

        if (CrmMetadataConstants.OP_IN.equals(operator)) {
            List<String> rawVals = extractInValues(cond);
            if (rawVals.isEmpty()) {
                throw new ServiceException("IN 操作符必须提供至少一个筛选值", ErrorCodeConstants.BAD_REQUEST);
            }
            if (CrmMetadataConstants.VALUE_COL_NUM.equals(param.getValueColumn())) {
                List<BigDecimal> numList = new ArrayList<>(rawVals.size());
                for (String s : rawVals) {
                    numList.add(parseDecimal(s, def.getFieldLabel()));
                }
                param.setNumValues(numList);
            } else {
                param.setStrValues(rawVals);
            }
            return param;
        }

        String scalar = cond.getValue() != null ? cond.getValue().trim() : "";
        if (!StringUtils.hasText(scalar)) {
            throw new ServiceException("筛选值不能为空: " + def.getFieldLabel(), ErrorCodeConstants.BAD_REQUEST);
        }

        if (CrmMetadataConstants.VALUE_COL_NUM.equals(param.getValueColumn())) {
            param.setNumValue(parseDecimal(scalar, def.getFieldLabel()));
        } else if (CrmMetadataConstants.VALUE_COL_DATE.equals(param.getValueColumn())) {
            LocalDateTime parsed = parseDateTime(scalar, def.getFieldLabel());
            param.setDateValue(parsed);
            if (isDateOnlyString(scalar) && (CrmMetadataConstants.OP_EQ.equals(operator) || CrmMetadataConstants.OP_NEQ.equals(operator))) {
                param.setDateEndValue(parsed.plusDays(1));
            }
        } else if (CrmMetadataConstants.VALUE_COL_BOOL.equals(param.getValueColumn())) {
            Boolean parsedBool = parseBooleanStrict(scalar, def.getFieldLabel());
            param.setBoolValue(Boolean.TRUE.equals(parsedBool) ? 1 : 0);
        } else {
            param.setStrValue(scalar);
        }
        return param;
    }

    private CrmCustomFieldValue buildProjectedEntity(Long tenantId,
                                                     String objectType,
                                                     Long recordId,
                                                     CrmCustomFieldDef def,
                                                     CustomFieldValueItemDTO item,
                                                     String operator,
                                                     LocalDateTime now) {
        String fieldType = def.getFieldType();
        String valueStr = null;
        BigDecimal valueNum = null;
        LocalDateTime valueDate = null;
        Integer valueBool = null;
        String valueJson = null;

        if (CrmMetadataConstants.TYPE_TEXT.equals(fieldType)) {
            String text = trimToNull(item.getTextValue());
            if (text == null) {
                return null;
            }
            if (text.length() > MAX_TEXT_LENGTH) {
                throw new ServiceException(def.getFieldLabel() + " 长度不能超过" + MAX_TEXT_LENGTH + "个字符", ErrorCodeConstants.BAD_REQUEST);
            }
            valueStr = text;
        } else if (CrmMetadataConstants.TYPE_TEXTAREA.equals(fieldType)) {
            String text = trimToNull(item.getTextValue());
            if (text == null) {
                return null;
            }
            if (text.length() > MAX_TEXTAREA_LENGTH) {
                throw new ServiceException(def.getFieldLabel() + " 长度不能超过" + MAX_TEXTAREA_LENGTH + "个字符", ErrorCodeConstants.BAD_REQUEST);
            }
            valueJson = text;
            valueStr = text.length() > MAX_TEXT_LENGTH ? text.substring(0, MAX_TEXT_LENGTH) : text;
        } else if (CrmMetadataConstants.TYPE_NUMBER.equals(fieldType)) {
            BigDecimal num = resolveDecimalInput(item, def.getFieldLabel());
            if (num == null) {
                return null;
            }
            valueNum = num.setScale(4, RoundingMode.HALF_UP);
            valueStr = num.stripTrailingZeros().toPlainString();
        } else if (CrmMetadataConstants.TYPE_CURRENCY.equals(fieldType)) {
            BigDecimal num = resolveDecimalInput(item, def.getFieldLabel());
            if (num == null) {
                return null;
            }
            BigDecimal scaled = num.setScale(2, RoundingMode.HALF_UP);
            valueNum = scaled;
            valueStr = scaled.toPlainString();
        } else if (CrmMetadataConstants.TYPE_DATE.equals(fieldType)) {
            String rawDate = trimToNull(item.getTextValue());
            if (rawDate == null) {
                return null;
            }
            LocalDateTime parsed = parseDateTime(rawDate, def.getFieldLabel());
            valueDate = parsed;
            valueStr = isDateOnlyString(rawDate) ? parsed.toLocalDate().format(DATE_ONLY_FMT) : parsed.format(DATE_TIME_FMT);
        } else if (CrmMetadataConstants.TYPE_SELECT.equals(fieldType)) {
            String selected = trimToNull(item.getTextValue());
            if (selected == null) {
                return null;
            }
            Set<String> allowed = extractAllowedOptionValues(def);
            if (!allowed.contains(selected)) {
                throw new ServiceException(def.getFieldLabel() + " 选项值不在允许范围内: " + selected, ErrorCodeConstants.BAD_REQUEST);
            }
            valueStr = selected;
        } else if (CrmMetadataConstants.TYPE_MULTI_SELECT.equals(fieldType)) {
            List<String> selectedList = resolveMultiSelectInput(item);
            if (selectedList.isEmpty()) {
                return null;
            }
            Set<String> allowed = extractAllowedOptionValues(def);
            for (String v : selectedList) {
                if (!allowed.contains(v)) {
                    throw new ServiceException(def.getFieldLabel() + " 多选值不在允许范围内: " + v, ErrorCodeConstants.BAD_REQUEST);
                }
            }
            valueJson = writeJsonString(selectedList);
            String joined = String.join(",", selectedList);
            valueStr = joined.length() > MAX_TEXT_LENGTH ? joined.substring(0, MAX_TEXT_LENGTH) : joined;
        } else if (CrmMetadataConstants.TYPE_BOOLEAN.equals(fieldType)) {
            Boolean flag = resolveBooleanInput(item, def.getFieldLabel());
            if (flag == null) {
                return null;
            }
            valueBool = Boolean.TRUE.equals(flag) ? 1 : 0;
            valueStr = Boolean.TRUE.equals(flag) ? "true" : "false";
        } else if (CrmMetadataConstants.TYPE_USER_REF.equals(fieldType)) {
            Long userRefId = resolveUserRefIdInput(item, def.getFieldLabel());
            if (userRefId == null) {
                return null;
            }
            valueNum = BigDecimal.valueOf(userRefId);
            valueStr = String.valueOf(userRefId);
            UserRefSnapshotPayload snapshot = new UserRefSnapshotPayload();
            snapshot.setUserId(userRefId);
            snapshot.setUserName(trimToNull(item.getUserRefName()));
            valueJson = writeJsonString(snapshot);
        } else {
            throw new ServiceException("不支持的字段类型: " + fieldType, ErrorCodeConstants.BAD_REQUEST);
        }

        CrmCustomFieldValue entity = new CrmCustomFieldValue();
        entity.setTenantId(tenantId);
        entity.setObjectType(objectType);
        entity.setRecordId(recordId);
        entity.setFieldId(def.getFieldId());
        entity.setFieldKey(def.getFieldKey());
        entity.setValueStr(valueStr);
        entity.setValueNum(valueNum);
        entity.setValueDate(valueDate);
        entity.setValueBool(valueBool);
        entity.setValueJson(valueJson);
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return entity;
    }

    private CrmRecordFieldValuesVO assembleRecordValuesVO(String objectType,
                                                          Long recordId,
                                                          List<CrmCustomFieldDef> activeDefs,
                                                          List<CrmCustomFieldValue> storedValues) {
        Map<Long, CrmCustomFieldValue> valByFieldId = new HashMap<>();
        if (storedValues != null) {
            for (CrmCustomFieldValue val : storedValues) {
                valByFieldId.put(val.getFieldId(), val);
            }
        }

        List<CustomFieldValueItemVO> items = new ArrayList<>(activeDefs.size());
        for (CrmCustomFieldDef def : activeDefs) {
            CrmCustomFieldValue stored = valByFieldId.get(def.getFieldId());
            items.add(toValueItemVO(def, stored));
        }

        CrmRecordFieldValuesVO vo = new CrmRecordFieldValuesVO();
        vo.setObjectType(objectType);
        vo.setRecordId(recordId);
        vo.setItems(items);
        return vo;
    }

    private CustomFieldValueItemVO toValueItemVO(CrmCustomFieldDef def, CrmCustomFieldValue stored) {
        CustomFieldValueItemVO vo = new CustomFieldValueItemVO();
        vo.setFieldId(def.getFieldId());
        vo.setFieldKey(def.getFieldKey());
        vo.setFieldLabel(def.getFieldLabel());
        vo.setFieldType(def.getFieldType());

        if (stored == null) {
            vo.setDisplayValue("");
            return vo;
        }

        String fieldType = def.getFieldType();
        if (CrmMetadataConstants.TYPE_TEXT.equals(fieldType)) {
            vo.setTextValue(stored.getValueStr());
            vo.setDisplayValue(stored.getValueStr() != null ? stored.getValueStr() : "");
        } else if (CrmMetadataConstants.TYPE_TEXTAREA.equals(fieldType)) {
            String fullText = stored.getValueJson() != null ? stored.getValueJson() : stored.getValueStr();
            vo.setTextValue(fullText);
            vo.setDisplayValue(fullText != null ? fullText : "");
        } else if (CrmMetadataConstants.TYPE_NUMBER.equals(fieldType)) {
            BigDecimal num = stored.getValueNum();
            vo.setNumberValue(num);
            if (num != null) {
                String formatted = num.stripTrailingZeros().toPlainString();
                vo.setTextValue(formatted);
                vo.setDisplayValue(formatted);
            } else {
                vo.setDisplayValue("");
            }
        } else if (CrmMetadataConstants.TYPE_CURRENCY.equals(fieldType)) {
            BigDecimal num = stored.getValueNum();
            vo.setNumberValue(num);
            if (num != null) {
                String plain = num.setScale(2, RoundingMode.HALF_UP).toPlainString();
                vo.setTextValue(plain);
                vo.setDisplayValue("¥" + plain);
            } else {
                vo.setDisplayValue("");
            }
        } else if (CrmMetadataConstants.TYPE_DATE.equals(fieldType)) {
            String formatted = stored.getValueStr();
            if (!StringUtils.hasText(formatted) && stored.getValueDate() != null) {
                formatted = stored.getValueDate().format(DATE_TIME_FMT);
            }
            vo.setTextValue(formatted);
            vo.setDisplayValue(formatted != null ? formatted : "");
        } else if (CrmMetadataConstants.TYPE_SELECT.equals(fieldType)) {
            String val = stored.getValueStr();
            vo.setTextValue(val);
            Map<String, String> labelMap = buildOptionLabelMap(def);
            vo.setDisplayValue(val != null ? labelMap.getOrDefault(val, val) : "");
        } else if (CrmMetadataConstants.TYPE_MULTI_SELECT.equals(fieldType)) {
            List<String> multi = parseStringList(stored.getValueJson());
            vo.setMultiValues(multi);
            Map<String, String> labelMap = buildOptionLabelMap(def);
            List<String> labels = new ArrayList<>(multi.size());
            for (String v : multi) {
                labels.add(labelMap.getOrDefault(v, v));
            }
            vo.setDisplayValue(String.join("、", labels));
        } else if (CrmMetadataConstants.TYPE_BOOLEAN.equals(fieldType)) {
            Boolean flag = stored.getValueBool() != null ? Integer.valueOf(1).equals(stored.getValueBool()) : null;
            vo.setBoolValue(flag);
            vo.setTextValue(flag != null ? String.valueOf(flag) : null);
            vo.setDisplayValue(flag == null ? "" : (Boolean.TRUE.equals(flag) ? "是" : "否"));
        } else if (CrmMetadataConstants.TYPE_USER_REF.equals(fieldType)) {
            Long uid = stored.getValueNum() != null ? stored.getValueNum().longValue() : null;
            UserRefSnapshotPayload snapshot = parseUserRefSnapshot(stored.getValueJson());
            if (uid == null && snapshot != null) {
                uid = snapshot.getUserId();
            }
            String userName = snapshot != null && StringUtils.hasText(snapshot.getUserName())
                    ? snapshot.getUserName()
                    : (uid != null ? "用户#" + uid : "");
            vo.setUserRefId(uid);
            vo.setUserRefName(snapshot != null ? snapshot.getUserName() : null);
            vo.setTextValue(uid != null ? String.valueOf(uid) : null);
            vo.setDisplayValue(userName);
        }
        return vo;
    }

    private BigDecimal resolveDecimalInput(CustomFieldValueItemDTO item, String fieldLabel) {
        if (item.getNumberValue() != null) {
            return item.getNumberValue();
        }
        String text = trimToNull(item.getTextValue());
        if (text == null) {
            return null;
        }
        return parseDecimal(text, fieldLabel);
    }

    private BigDecimal parseDecimal(String raw, String fieldLabel) {
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new ServiceException(fieldLabel + " 数值格式不合法: " + raw, ErrorCodeConstants.BAD_REQUEST);
        }
    }

    private LocalDateTime parseDateTime(String raw, String fieldLabel) {
        String trimmed = raw.trim();
        try {
            if (isDateOnlyString(trimmed)) {
                return LocalDate.parse(trimmed, DATE_ONLY_FMT).atStartOfDay();
            }
            if (trimmed.contains("T")) {
                return LocalDateTime.parse(trimmed, ISO_DATE_TIME_FMT);
            }
            return LocalDateTime.parse(trimmed, DATE_TIME_FMT);
        } catch (DateTimeParseException ex) {
            throw new ServiceException(
                    fieldLabel + " 日期格式不合法，支持 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss",
                    ErrorCodeConstants.BAD_REQUEST
            );
        }
    }

    private boolean isDateOnlyString(String raw) {
        return raw.length() == 10 && raw.charAt(4) == '-' && raw.charAt(7) == '-';
    }

    private Boolean resolveBooleanInput(CustomFieldValueItemDTO item, String fieldLabel) {
        if (item.getBoolValue() != null) {
            return item.getBoolValue();
        }
        String text = trimToNull(item.getTextValue());
        if (text == null) {
            return null;
        }
        return parseBooleanStrict(text, fieldLabel);
    }

    private Boolean parseBooleanStrict(String raw, String fieldLabel) {
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(lower) || "1".equals(lower)) {
            return Boolean.TRUE;
        }
        if ("false".equals(lower) || "0".equals(lower)) {
            return Boolean.FALSE;
        }
        throw new ServiceException(fieldLabel + " 布尔值格式不合法，仅允许 true/false/1/0", ErrorCodeConstants.BAD_REQUEST);
    }

    private Long resolveUserRefIdInput(CustomFieldValueItemDTO item, String fieldLabel) {
        Long uid = item.getUserRefId();
        if (uid == null) {
            String text = trimToNull(item.getTextValue());
            if (text == null) {
                return null;
            }
            try {
                uid = Long.parseLong(text);
            } catch (NumberFormatException ex) {
                throw new ServiceException(fieldLabel + " 人员引用ID格式不合法", ErrorCodeConstants.BAD_REQUEST);
            }
        }
        if (uid <= 0) {
            throw new ServiceException(fieldLabel + " 人员引用ID必须为正整数", ErrorCodeConstants.BAD_REQUEST);
        }
        return uid;
    }

    private List<String> resolveMultiSelectInput(CustomFieldValueItemDTO item) {
        Set<String> normalized = new LinkedHashSet<>();
        if (item.getMultiValues() != null && !item.getMultiValues().isEmpty()) {
            for (String v : item.getMultiValues()) {
                if (StringUtils.hasText(v)) {
                    normalized.add(v.trim());
                }
            }
        } else if (StringUtils.hasText(item.getTextValue())) {
            String[] parts = item.getTextValue().split(",");
            for (String part : parts) {
                if (StringUtils.hasText(part)) {
                    normalized.add(part.trim());
                }
            }
        }
        return new ArrayList<>(normalized);
    }

    private Set<String> extractAllowedOptionValues(CrmCustomFieldDef def) {
        List<CustomFieldOptionVO> options = fieldDefService.parseOptions(def.getOptionsJson());
        Set<String> allowed = new HashSet<>();
        for (CustomFieldOptionVO opt : options) {
            if (StringUtils.hasText(opt.getValue())) {
                allowed.add(opt.getValue());
            }
        }
        return allowed;
    }

    private Map<String, String> buildOptionLabelMap(CrmCustomFieldDef def) {
        List<CustomFieldOptionVO> options = fieldDefService.parseOptions(def.getOptionsJson());
        Map<String, String> map = new HashMap<>();
        for (CustomFieldOptionVO opt : options) {
            map.put(opt.getValue(), opt.getLabel());
        }
        return map;
    }

    private String resolveValueColumn(String fieldType) {
        if (CrmMetadataConstants.TYPE_NUMBER.equals(fieldType)
                || CrmMetadataConstants.TYPE_CURRENCY.equals(fieldType)
                || CrmMetadataConstants.TYPE_USER_REF.equals(fieldType)) {
            return CrmMetadataConstants.VALUE_COL_NUM;
        }
        if (CrmMetadataConstants.TYPE_DATE.equals(fieldType)) {
            return CrmMetadataConstants.VALUE_COL_DATE;
        }
        if (CrmMetadataConstants.TYPE_BOOLEAN.equals(fieldType)) {
            return CrmMetadataConstants.VALUE_COL_BOOL;
        }
        if (CrmMetadataConstants.TYPE_MULTI_SELECT.equals(fieldType)) {
            return CrmMetadataConstants.VALUE_COL_JSON;
        }
        return CrmMetadataConstants.VALUE_COL_STR;
    }

    private String normalizeOperator(String rawOp) {
        if (!StringUtils.hasText(rawOp)) {
            throw new ServiceException("筛选操作符不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String normalized = rawOp.trim().toUpperCase(Locale.ROOT);
        if (!CrmMetadataConstants.SUPPORTED_OPERATORS.contains(normalized)) {
            throw new ServiceException("不支持的筛选操作符: " + rawOp, ErrorCodeConstants.BAD_REQUEST);
        }
        return normalized;
    }

    private void validateOperatorForFieldType(String fieldType, String operator, String fieldLabel) {
        if (CrmMetadataConstants.OP_IS_EMPTY.equals(operator)
                || CrmMetadataConstants.OP_EQ.equals(operator)
                || CrmMetadataConstants.OP_NEQ.equals(operator)) {
            return;
        }
        if (CrmMetadataConstants.OP_CONTAINS.equals(operator)) {
            boolean allowed = CrmMetadataConstants.TYPE_TEXT.equals(fieldType)
                    || CrmMetadataConstants.TYPE_TEXTAREA.equals(fieldType)
                    || CrmMetadataConstants.TYPE_MULTI_SELECT.equals(fieldType);
            if (!allowed) {
                throw new ServiceException(fieldLabel + " 不支持 CONTAINS 筛选操作符", ErrorCodeConstants.BAD_REQUEST);
            }
            return;
        }
        if (CrmMetadataConstants.OP_IN.equals(operator)) {
            boolean allowed = !CrmMetadataConstants.TYPE_BOOLEAN.equals(fieldType)
                    && !CrmMetadataConstants.TYPE_DATE.equals(fieldType);
            if (!allowed) {
                throw new ServiceException(fieldLabel + " 不支持 IN 筛选操作符", ErrorCodeConstants.BAD_REQUEST);
            }
            return;
        }
        // GT / GTE / LT / LTE 仅限数值、金额与日期类型
        boolean rangeAllowed = CrmMetadataConstants.TYPE_NUMBER.equals(fieldType)
                || CrmMetadataConstants.TYPE_CURRENCY.equals(fieldType)
                || CrmMetadataConstants.TYPE_DATE.equals(fieldType);
        if (!rangeAllowed) {
            throw new ServiceException(fieldLabel + " 不支持范围比较操作符: " + operator, ErrorCodeConstants.BAD_REQUEST);
        }
    }

    private boolean isNegativeOperator(String operator) {
        return CrmMetadataConstants.OP_IS_EMPTY.equals(operator) || CrmMetadataConstants.OP_NEQ.equals(operator);
    }

    private List<String> extractInValues(ViewFilterConditionDTO cond) {
        List<String> result = new ArrayList<>();
        if (cond.getValues() != null && !cond.getValues().isEmpty()) {
            for (String v : cond.getValues()) {
                if (StringUtils.hasText(v)) {
                    result.add(v.trim());
                }
            }
        } else if (StringUtils.hasText(cond.getValue())) {
            String[] split = cond.getValue().split(",");
            for (String s : split) {
                if (StringUtils.hasText(s)) {
                    result.add(s.trim());
                }
            }
        }
        return result;
    }

    private String normalizeLogic(String rawLogic) {
        if (!StringUtils.hasText(rawLogic)) {
            return CrmMetadataConstants.LOGIC_AND;
        }
        String normalized = rawLogic.trim().toUpperCase(Locale.ROOT);
        if (!CrmMetadataConstants.LOGIC_AND.equals(normalized) && !CrmMetadataConstants.LOGIC_OR.equals(normalized)) {
            throw new ServiceException("筛选组合逻辑仅支持 AND 或 OR", ErrorCodeConstants.BAD_REQUEST);
        }
        return normalized;
    }

    private List<Long> sanitizeCandidateIds(List<Long> candidateIds) {
        if (candidateIds == null || candidateIds.isEmpty()) {
            return null;
        }
        List<Long> cleaned = deduplicateLongs(candidateIds);
        return cleaned.isEmpty() ? null : cleaned;
    }

    private List<Long> deduplicateLongs(List<Long> ids) {
        Set<Long> set = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null && id > 0) {
                set.add(id);
            }
        }
        return new ArrayList<>(set);
    }

    private void validateRecordId(Long recordId) {
        if (recordId == null || recordId <= 0) {
            throw new ServiceException("业务记录ID不合法", ErrorCodeConstants.BAD_REQUEST);
        }
    }

    private List<String> parseStringList(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
            return list != null ? list : Collections.emptyList();
        } catch (JsonProcessingException ex) {
            return Collections.emptyList();
        }
    }

    private UserRefSnapshotPayload parseUserRefSnapshot(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, UserRefSnapshotPayload.class);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private String writeJsonString(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new ServiceException("自定义字段值序列化失败", ErrorCodeConstants.INTERNAL_SERVER_ERROR, ex);
        }
    }

    private String trimToNull(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        return raw.trim();
    }
}
