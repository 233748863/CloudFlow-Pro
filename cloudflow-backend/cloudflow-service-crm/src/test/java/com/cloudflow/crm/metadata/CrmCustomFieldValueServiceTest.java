package com.cloudflow.crm.metadata;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.crm.metadata.constant.CrmMetadataConstants;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldFilterQueryDTO;
import com.cloudflow.crm.metadata.dto.CrmRecordFieldValuesSaveDTO;
import com.cloudflow.crm.metadata.dto.CustomFieldIndexFilterParam;
import com.cloudflow.crm.metadata.dto.CustomFieldValueItemDTO;
import com.cloudflow.crm.metadata.dto.ViewFilterConditionDTO;
import com.cloudflow.crm.metadata.entity.CrmCustomFieldDef;
import com.cloudflow.crm.metadata.entity.CrmCustomFieldValue;
import com.cloudflow.crm.metadata.mapper.CrmCustomFieldDefMapper;
import com.cloudflow.crm.metadata.mapper.CrmCustomFieldValueMapper;
import com.cloudflow.crm.metadata.service.CrmCustomFieldDefService;
import com.cloudflow.crm.metadata.service.CrmCustomFieldValueService;
import com.cloudflow.crm.metadata.service.CrmMetadataSecurityHelper;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldFilterResultVO;
import com.cloudflow.crm.metadata.vo.CrmRecordFieldValuesVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自定义字段强类型索引值读写与筛选单元测试：覆盖 9 种数据类型校验、索引列投影与白名单查询。
 */
class CrmCustomFieldValueServiceTest {

    private CrmCustomFieldDefMapper fieldDefMapper;
    private CrmCustomFieldValueMapper fieldValueMapper;
    private CrmCustomFieldValueService fieldValueService;

    @BeforeEach
    void setUp() {
        fieldDefMapper = mock(CrmCustomFieldDefMapper.class);
        fieldValueMapper = mock(CrmCustomFieldValueMapper.class);
        CrmMetadataSecurityHelper securityHelper = new CrmMetadataSecurityHelper();
        ObjectMapper objectMapper = new ObjectMapper();
        CrmCustomFieldDefService fieldDefService = new CrmCustomFieldDefService(
                fieldDefMapper, fieldValueMapper, securityHelper, objectMapper
        );
        fieldValueService = new CrmCustomFieldValueService(
                fieldDefService, fieldValueMapper, securityHelper, objectMapper
        );

        TenantContext.setTenantId(100000L);
        UserContext.setTenantId(100000L);
        UserContext.setUserId(20L);
        UserContext.setUserName("sales_zhang");
        UserContext.setPermissions(Set.of("crm:customer:list", "crm:customer:edit"));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    void validatesAndProjectsAllNineFieldTypesIntoTypedColumns() {
        List<CrmCustomFieldDef> allNineDefs = buildAllNineFieldDefs();
        when(fieldDefMapper.selectListByObject(100000L, "CUSTOMER", false)).thenReturn(allNineDefs);
        when(fieldValueMapper.selectByRecord(100000L, "CUSTOMER", 9001L)).thenReturn(Collections.emptyList());

        CustomFieldValueItemDTO textItem = item("short_note");
        textItem.setTextValue("重点制造行业");

        CustomFieldValueItemDTO textareaItem = item("tech_arch");
        textareaItem.setTextValue("私有化 Kubernetes + MySQL 8.0 集群部署方案");

        CustomFieldValueItemDTO numberItem = item("seat_count");
        numberItem.setNumberValue(new BigDecimal("250"));

        CustomFieldValueItemDTO currencyItem = item("annual_budget");
        currencyItem.setNumberValue(new BigDecimal("680000.5"));

        CustomFieldValueItemDTO dateItem = item("renewal_date");
        dateItem.setTextValue("2026-12-31");

        CustomFieldValueItemDTO selectItem = item("deploy_mode");
        selectItem.setTextValue("PRIVATE");

        CustomFieldValueItemDTO multiItem = item("cert_tags");
        multiItem.setMultiValues(Arrays.asList("ISO27001", "MLPS3"));

        CustomFieldValueItemDTO boolItem = item("vip_support");
        boolItem.setBoolValue(Boolean.TRUE);

        CustomFieldValueItemDTO userRefItem = item("solution_architect");
        userRefItem.setUserRefId(305L);
        userRefItem.setUserRefName("李架构");

        CrmRecordFieldValuesSaveDTO saveDTO = new CrmRecordFieldValuesSaveDTO();
        saveDTO.setRecordId(9001L);
        saveDTO.setValues(Arrays.asList(
                textItem, textareaItem, numberItem, currencyItem, dateItem,
                selectItem, multiItem, boolItem, userRefItem
        ));

        CrmRecordFieldValuesVO result = fieldValueService.saveRecordValues("CUSTOMER", saveDTO);
        assertNotNull(result);

        ArgumentCaptor<CrmCustomFieldValue> captor = ArgumentCaptor.forClass(CrmCustomFieldValue.class);
        verify(fieldValueMapper, times(9)).upsertValue(captor.capture());

        Map<String, CrmCustomFieldValue> byKey = new HashMap<>();
        for (CrmCustomFieldValue captured : captor.getAllValues()) {
            byKey.put(captured.getFieldKey(), captured);
        }

        assertEquals("重点制造行业", byKey.get("short_note").getValueStr());
        assertNull(byKey.get("short_note").getValueNum());

        assertEquals("私有化 Kubernetes + MySQL 8.0 集群部署方案", byKey.get("tech_arch").getValueJson());
        assertEquals("私有化 Kubernetes + MySQL 8.0 集群部署方案", byKey.get("tech_arch").getValueStr());

        assertEquals(0, new BigDecimal("250").compareTo(byKey.get("seat_count").getValueNum()));
        assertEquals(new BigDecimal("680000.50"), byKey.get("annual_budget").getValueNum());
        assertEquals(LocalDateTime.of(2026, 12, 31, 0, 0), byKey.get("renewal_date").getValueDate());
        assertEquals("PRIVATE", byKey.get("deploy_mode").getValueStr());
        assertEquals("[\"ISO27001\",\"MLPS3\"]", byKey.get("cert_tags").getValueJson());
        assertEquals("ISO27001,MLPS3", byKey.get("cert_tags").getValueStr());
        assertEquals(Integer.valueOf(1), byKey.get("vip_support").getValueBool());
        assertEquals(0, new BigDecimal("305").compareTo(byKey.get("solution_architect").getValueNum()));
        assertEquals("305", byKey.get("solution_architect").getValueStr());
        assertTrue(byKey.get("solution_architect").getValueJson().contains("李架构"));
    }

    @Test
    void rejectsMissingRequiredFieldAndInvalidTypedValues() {
        CrmCustomFieldDef requiredBudget = def(1L, "annual_budget", "年预算", CrmMetadataConstants.TYPE_CURRENCY, 1, 1, null);
        CrmCustomFieldDef deploySelect = def(
                2L, "deploy_mode", "部署模式", CrmMetadataConstants.TYPE_SELECT, 0, 1,
                "[{\"value\":\"SAAS\",\"label\":\"公有云\"}]"
        );
        when(fieldDefMapper.selectListByObject(100000L, "CUSTOMER", false))
                .thenReturn(Arrays.asList(requiredBudget, deploySelect));

        CrmRecordFieldValuesSaveDTO missingReq = new CrmRecordFieldValuesSaveDTO();
        missingReq.setRecordId(9001L);
        missingReq.setValues(Collections.emptyList());
        ServiceException reqEx = assertThrows(
                ServiceException.class,
                () -> fieldValueService.saveRecordValues("CUSTOMER", missingReq)
        );
        assertEquals(ErrorCodeConstants.BAD_REQUEST, reqEx.getCode());

        CustomFieldValueItemDTO badNumber = item("annual_budget");
        badNumber.setTextValue("not_a_number");
        CrmRecordFieldValuesSaveDTO badNumSave = new CrmRecordFieldValuesSaveDTO();
        badNumSave.setRecordId(9001L);
        badNumSave.setValues(Collections.singletonList(badNumber));
        ServiceException numEx = assertThrows(
                ServiceException.class,
                () -> fieldValueService.saveRecordValues("CUSTOMER", badNumSave)
        );
        assertEquals(ErrorCodeConstants.BAD_REQUEST, numEx.getCode());

        CustomFieldValueItemDTO goodBudget = item("annual_budget");
        goodBudget.setNumberValue(new BigDecimal("500000"));
        CustomFieldValueItemDTO badSelect = item("deploy_mode");
        badSelect.setTextValue("ILLEGAL_OPTION");
        CrmRecordFieldValuesSaveDTO badSelSave = new CrmRecordFieldValuesSaveDTO();
        badSelSave.setRecordId(9001L);
        badSelSave.setValues(Arrays.asList(goodBudget, badSelect));
        ServiceException selEx = assertThrows(
                ServiceException.class,
                () -> fieldValueService.saveRecordValues("CUSTOMER", badSelSave)
        );
        assertEquals(ErrorCodeConstants.BAD_REQUEST, selEx.getCode());
    }

    @Test
    void filtersRecordIdsUsingWhitelistedOperatorsAndRejectsDisallowedOperators() {
        CrmCustomFieldDef budgetDef = def(10L, "annual_budget", "年采购预算", CrmMetadataConstants.TYPE_CURRENCY, 0, 1, null);
        CrmCustomFieldDef modeDef = def(
                11L, "deploy_mode", "部署模式", CrmMetadataConstants.TYPE_SELECT, 0, 1,
                "[{\"value\":\"PRIVATE\",\"label\":\"私有化\"}]"
        );
        CrmCustomFieldDef unfilterableDef = def(12L, "secret_note", "内部备注", CrmMetadataConstants.TYPE_TEXT, 0, 0, null);
        when(fieldDefMapper.selectListByObject(100000L, "CUSTOMER", false))
                .thenReturn(Arrays.asList(budgetDef, modeDef, unfilterableDef));

        when(fieldValueMapper.selectRecordIdsByPositiveCondition(
                eq(100000L), eq("CUSTOMER"), any(CustomFieldIndexFilterParam.class), isNull()
        )).thenReturn(Arrays.asList(101L, 102L, 103L));
        when(fieldValueMapper.selectRecordIdsByPositiveCondition(
                eq(100000L), eq("CUSTOMER"), any(CustomFieldIndexFilterParam.class), eq(Arrays.asList(101L, 102L, 103L))
        )).thenReturn(Arrays.asList(102L, 103L));

        ViewFilterConditionDTO cond1 = new ViewFilterConditionDTO();
        cond1.setFieldKey("annual_budget");
        cond1.setOperator("GTE");
        cond1.setValue("500000");

        ViewFilterConditionDTO cond2 = new ViewFilterConditionDTO();
        cond2.setFieldKey("deploy_mode");
        cond2.setOperator("EQ");
        cond2.setValue("PRIVATE");

        CrmCustomFieldFilterQueryDTO query = new CrmCustomFieldFilterQueryDTO();
        query.setLogic("AND");
        query.setConditions(Arrays.asList(cond1, cond2));

        CrmCustomFieldFilterResultVO result = fieldValueService.filterRecordIds("CUSTOMER", query);
        assertTrue(Boolean.TRUE.equals(result.getFilterApplied()));
        assertEquals(Arrays.asList(102L, 103L), result.getMatchedRecordIds());
        assertEquals(Integer.valueOf(2), result.getTotalMatched());

        // 校验禁止非白名单操作符与未开启 filterableFlag 字段
        ViewFilterConditionDTO badOp = new ViewFilterConditionDTO();
        badOp.setFieldKey("annual_budget");
        badOp.setOperator("LIKE OR 1=1");
        badOp.setValue("500");
        CrmCustomFieldFilterQueryDTO badOpQuery = new CrmCustomFieldFilterQueryDTO();
        badOpQuery.setConditions(Collections.singletonList(badOp));
        assertThrows(ServiceException.class, () -> fieldValueService.filterRecordIds("CUSTOMER", badOpQuery));

        ViewFilterConditionDTO nonFilterable = new ViewFilterConditionDTO();
        nonFilterable.setFieldKey("secret_note");
        nonFilterable.setOperator("EQ");
        nonFilterable.setValue("x");
        CrmCustomFieldFilterQueryDTO nonFilterableQuery = new CrmCustomFieldFilterQueryDTO();
        nonFilterableQuery.setConditions(Collections.singletonList(nonFilterable));
        assertThrows(ServiceException.class, () -> fieldValueService.filterRecordIds("CUSTOMER", nonFilterableQuery));
    }

    private List<CrmCustomFieldDef> buildAllNineFieldDefs() {
        return Arrays.asList(
                def(1L, "short_note", "简注", CrmMetadataConstants.TYPE_TEXT, 1, 1, null),
                def(2L, "tech_arch", "技术架构", CrmMetadataConstants.TYPE_TEXTAREA, 0, 1, null),
                def(3L, "seat_count", "坐席数", CrmMetadataConstants.TYPE_NUMBER, 0, 1, null),
                def(4L, "annual_budget", "年采购预算", CrmMetadataConstants.TYPE_CURRENCY, 1, 1, null),
                def(5L, "renewal_date", "续约日期", CrmMetadataConstants.TYPE_DATE, 0, 1, null),
                def(6L, "deploy_mode", "部署模式", CrmMetadataConstants.TYPE_SELECT, 0, 1,
                        "[{\"value\":\"SAAS\",\"label\":\"公有云\"},{\"value\":\"PRIVATE\",\"label\":\"私有化\"}]"),
                def(7L, "cert_tags", "合规资质", CrmMetadataConstants.TYPE_MULTI_SELECT, 0, 1,
                        "[{\"value\":\"ISO27001\",\"label\":\"ISO27001\"},{\"value\":\"MLPS3\",\"label\":\"等保三级\"}]"),
                def(8L, "vip_support", "专属服务", CrmMetadataConstants.TYPE_BOOLEAN, 0, 1, null),
                def(9L, "solution_architect", "售前架构师", CrmMetadataConstants.TYPE_USER_REF, 0, 1, null)
        );
    }

    private CrmCustomFieldDef def(Long id, String key, String label, String type,
                                  int required, int filterable, String optionsJson) {
        CrmCustomFieldDef d = new CrmCustomFieldDef();
        d.setFieldId(id);
        d.setTenantId(100000L);
        d.setObjectType("CUSTOMER");
        d.setFieldKey(key);
        d.setFieldLabel(label);
        d.setFieldType(type);
        d.setRequiredFlag(required);
        d.setFilterableFlag(filterable);
        d.setOptionsJson(optionsJson);
        d.setStatus("ACTIVE");
        return d;
    }

    private CustomFieldValueItemDTO item(String key) {
        CustomFieldValueItemDTO dto = new CustomFieldValueItemDTO();
        dto.setFieldKey(key);
        return dto;
    }
}
