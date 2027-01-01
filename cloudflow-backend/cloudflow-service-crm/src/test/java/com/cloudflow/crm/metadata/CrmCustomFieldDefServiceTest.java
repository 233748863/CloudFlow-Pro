package com.cloudflow.crm.metadata;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.crm.metadata.constant.CrmMetadataConstants;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldDefSaveDTO;
import com.cloudflow.crm.metadata.dto.CustomFieldOptionDTO;
import com.cloudflow.crm.metadata.entity.CrmCustomFieldDef;
import com.cloudflow.crm.metadata.mapper.CrmCustomFieldDefMapper;
import com.cloudflow.crm.metadata.mapper.CrmCustomFieldValueMapper;
import com.cloudflow.crm.metadata.service.CrmCustomFieldDefService;
import com.cloudflow.crm.metadata.service.CrmMetadataSecurityHelper;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldDefVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自定义字段元数据定义服务单元测试：覆盖 fieldKey 正则校验、50 字段上限、5 大对象与 9 种类型规则。
 */
class CrmCustomFieldDefServiceTest {

    private CrmCustomFieldDefMapper fieldDefMapper;
    private CrmCustomFieldValueMapper fieldValueMapper;
    private CrmCustomFieldDefService fieldDefService;

    @BeforeEach
    void setUp() {
        fieldDefMapper = mock(CrmCustomFieldDefMapper.class);
        fieldValueMapper = mock(CrmCustomFieldValueMapper.class);
        CrmMetadataSecurityHelper securityHelper = new CrmMetadataSecurityHelper();
        ObjectMapper objectMapper = new ObjectMapper();
        fieldDefService = new CrmCustomFieldDefService(fieldDefMapper, fieldValueMapper, securityHelper, objectMapper);

        TenantContext.setTenantId(100000L);
        UserContext.setTenantId(100000L);
        UserContext.setUserId(10L);
        UserContext.setUserName("crm_admin");
        UserContext.setPermissions(Set.of("crm:custom-field:manage", "crm:customer:list"));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    void rejectsInvalidFieldKeysByStrictRegex() {
        List<String> invalidKeys = Arrays.asList(
                "A_budget",
                "1_budget",
                "a",
                "annual-budget",
                "annual budget",
                "a_very_long_field_key_name_exceeds_32_chars",
                "key;drop_table"
        );

        for (String badKey : invalidKeys) {
            CrmCustomFieldDefSaveDTO dto = baseFieldDto("CUSTOMER", badKey, "TEXT");
            ServiceException ex = assertThrows(ServiceException.class, () -> fieldDefService.createField(dto));
            assertEquals(ErrorCodeConstants.BAD_REQUEST, ex.getCode());
        }
        verify(fieldDefMapper, never()).insertDef(any(CrmCustomFieldDef.class));
    }

    @Test
    void createsValidFieldForSupportedObjectAndType() {
        CrmCustomFieldDefSaveDTO dto = baseFieldDto("CUSTOMER", "annual_budget", "CURRENCY");
        dto.setFieldLabel("年采购预算");
        dto.setRequiredFlag(Boolean.TRUE);
        dto.setFilterableFlag(Boolean.TRUE);
        dto.setDefaultVisibleFlag(Boolean.TRUE);

        when(fieldDefMapper.selectByTenantObjectAndKey(100000L, "CUSTOMER", "annual_budget")).thenReturn(null);
        when(fieldDefMapper.countActiveByTenantAndObject(100000L, "CUSTOMER")).thenReturn(12);
        when(fieldDefMapper.insertDef(any(CrmCustomFieldDef.class))).thenAnswer(invocation -> {
            CrmCustomFieldDef inserted = invocation.getArgument(0);
            inserted.setFieldId(501L);
            return 1;
        });

        CrmCustomFieldDefVO created = fieldDefService.createField(dto);
        assertNotNull(created);
        assertEquals(501L, created.getFieldId());
        assertEquals("CUSTOMER", created.getObjectType());
        assertEquals("annual_budget", created.getFieldKey());
        assertEquals("CURRENCY", created.getFieldType());
        assertTrue(Boolean.TRUE.equals(created.getRequiredFlag()));
        assertTrue(Boolean.TRUE.equals(created.getFilterableFlag()));
        assertTrue(Boolean.TRUE.equals(created.getDefaultVisibleFlag()));
    }

    @Test
    void enforcesFiftyActiveFieldsLimitOnCreateAndReEnable() {
        CrmCustomFieldDefSaveDTO dto = baseFieldDto("CUSTOMER", "extra_field_51", "TEXT");
        when(fieldDefMapper.selectByTenantObjectAndKey(100000L, "CUSTOMER", "extra_field_51")).thenReturn(null);
        when(fieldDefMapper.countActiveByTenantAndObject(100000L, "CUSTOMER"))
                .thenReturn(CrmMetadataConstants.MAX_ACTIVE_FIELDS_PER_OBJECT);

        ServiceException createEx = assertThrows(ServiceException.class, () -> fieldDefService.createField(dto));
        assertEquals(ErrorCodeConstants.BAD_REQUEST, createEx.getCode());
        assertTrue(createEx.getMessage().contains("50"));

        CrmCustomFieldDef disabledExisting = new CrmCustomFieldDef();
        disabledExisting.setFieldId(88L);
        disabledExisting.setTenantId(100000L);
        disabledExisting.setObjectType("CUSTOMER");
        disabledExisting.setFieldKey("legacy_code");
        disabledExisting.setFieldLabel("旧编码");
        disabledExisting.setFieldType("TEXT");
        disabledExisting.setStatus(CrmMetadataConstants.STATUS_DISABLED);
        when(fieldDefMapper.selectByTenantAndId(100000L, 88L)).thenReturn(disabledExisting);

        ServiceException enableEx = assertThrows(
                ServiceException.class,
                () -> fieldDefService.updateFieldStatus(88L, CrmMetadataConstants.STATUS_ACTIVE)
        );
        assertEquals(ErrorCodeConstants.BAD_REQUEST, enableEx.getCode());
        assertTrue(enableEx.getMessage().contains("50"));
    }

    @Test
    void rejectsDuplicateFieldKeyAndMissingSelectOptions() {
        CrmCustomFieldDef existing = new CrmCustomFieldDef();
        existing.setFieldId(10L);
        existing.setFieldKey("deploy_mode");
        when(fieldDefMapper.selectByTenantObjectAndKey(100000L, "CUSTOMER", "deploy_mode")).thenReturn(existing);

        CrmCustomFieldDefSaveDTO dupDto = baseFieldDto("CUSTOMER", "deploy_mode", "SELECT");
        ServiceException conflictEx = assertThrows(ServiceException.class, () -> fieldDefService.createField(dupDto));
        assertEquals(ErrorCodeConstants.CONFLICT, conflictEx.getCode());

        CrmCustomFieldDefSaveDTO selectWithoutOpts = baseFieldDto("CUSTOMER", "deploy_tier", "SELECT");
        selectWithoutOpts.setOptions(Collections.emptyList());
        when(fieldDefMapper.selectByTenantObjectAndKey(100000L, "CUSTOMER", "deploy_tier")).thenReturn(null);
        when(fieldDefMapper.countActiveByTenantAndObject(100000L, "CUSTOMER")).thenReturn(0);

        ServiceException optEx = assertThrows(ServiceException.class, () -> fieldDefService.createField(selectWithoutOpts));
        assertEquals(ErrorCodeConstants.BAD_REQUEST, optEx.getCode());

        CustomFieldOptionDTO opt1 = new CustomFieldOptionDTO();
        opt1.setValue("SAAS");
        opt1.setLabel("公有云 SaaS");
        CustomFieldOptionDTO opt2 = new CustomFieldOptionDTO();
        opt2.setValue("SAAS");
        opt2.setLabel("重复项");
        selectWithoutOpts.setOptions(Arrays.asList(opt1, opt2));
        ServiceException dupOptEx = assertThrows(ServiceException.class, () -> fieldDefService.createField(selectWithoutOpts));
        assertEquals(ErrorCodeConstants.BAD_REQUEST, dupOptEx.getCode());
    }

    @Test
    void rejectsImmutableFieldKeyOrTypeMutationOnUpdate() {
        CrmCustomFieldDef existing = new CrmCustomFieldDef();
        existing.setFieldId(201L);
        existing.setTenantId(100000L);
        existing.setObjectType("OPPORTUNITY");
        existing.setFieldKey("partner_name");
        existing.setFieldLabel("合作伙伴");
        existing.setFieldType("TEXT");
        existing.setStatus("ACTIVE");
        when(fieldDefMapper.selectByTenantAndId(100000L, 201L)).thenReturn(existing);

        CrmCustomFieldDefSaveDTO changeTypeDto = baseFieldDto("OPPORTUNITY", "partner_name", "NUMBER");
        ServiceException typeEx = assertThrows(ServiceException.class, () -> fieldDefService.updateField(201L, changeTypeDto));
        assertEquals(ErrorCodeConstants.BAD_REQUEST, typeEx.getCode());

        CrmCustomFieldDefSaveDTO changeKeyDto = baseFieldDto("OPPORTUNITY", "partner_code", "TEXT");
        ServiceException keyEx = assertThrows(ServiceException.class, () -> fieldDefService.updateField(201L, changeKeyDto));
        assertEquals(ErrorCodeConstants.BAD_REQUEST, keyEx.getCode());
    }

    private CrmCustomFieldDefSaveDTO baseFieldDto(String objectType, String fieldKey, String fieldType) {
        CrmCustomFieldDefSaveDTO dto = new CrmCustomFieldDefSaveDTO();
        dto.setObjectType(objectType);
        dto.setFieldKey(fieldKey);
        dto.setFieldLabel("测试字段");
        dto.setFieldType(fieldType);
        dto.setGroupName("扩展信息");
        return dto;
    }
}
