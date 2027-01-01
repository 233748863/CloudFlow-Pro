package com.cloudflow.crm.metadata;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.crm.metadata.constant.CrmMetadataConstants;
import com.cloudflow.crm.metadata.dto.CrmSavedViewSaveDTO;
import com.cloudflow.crm.metadata.dto.ViewFilterConditionDTO;
import com.cloudflow.crm.metadata.dto.ViewFilterDslDTO;
import com.cloudflow.crm.metadata.entity.CrmSavedView;
import com.cloudflow.crm.metadata.mapper.CrmSavedViewMapper;
import com.cloudflow.crm.metadata.service.CrmMetadataSecurityHelper;
import com.cloudflow.crm.metadata.service.CrmSavedViewService;
import com.cloudflow.crm.metadata.vo.CrmSavedViewVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 可保存共享多视图管理服务单元测试：覆盖共享范围权限隔离、个人视图独占边界与默认视图切换。
 */
class CrmSavedViewServiceTest {

    private CrmSavedViewMapper savedViewMapper;
    private CrmSavedViewService savedViewService;

    @BeforeEach
    void setUp() {
        savedViewMapper = mock(CrmSavedViewMapper.class);
        CrmMetadataSecurityHelper securityHelper = new CrmMetadataSecurityHelper();
        ObjectMapper objectMapper = new ObjectMapper();
        savedViewService = new CrmSavedViewService(savedViewMapper, securityHelper, objectMapper);

        TenantContext.setTenantId(100000L);
        UserContext.setTenantId(100000L);
        UserContext.setUserId(101L);
        UserContext.setUserName("sales_a");
        UserContext.setDeptId(20L);
        UserContext.setPermissions(Set.of("crm:customer:list", "crm:view:manage"));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    void enforcesSharePermissionForDeptAndTenantViews() {
        CrmSavedViewSaveDTO deptDto = baseViewDto("华东高价值客户看板", "KANBAN", "levelCode", "DEPT");
        ServiceException deptEx = assertThrows(ServiceException.class, () -> savedViewService.createView(deptDto));
        assertEquals(ErrorCodeConstants.FORBIDDEN, deptEx.getCode());

        CrmSavedViewSaveDTO tenantDto = baseViewDto("全公司重点客户", "TABLE", null, "TENANT");
        ServiceException tenantEx = assertThrows(ServiceException.class, () -> savedViewService.createView(tenantDto));
        assertEquals(ErrorCodeConstants.FORBIDDEN, tenantEx.getCode());

        UserContext.setPermissions(Set.of("crm:customer:list", "crm:view:manage", "crm:view:share"));
        when(savedViewMapper.insertView(any(CrmSavedView.class))).thenAnswer(invocation -> {
            CrmSavedView v = invocation.getArgument(0);
            v.setViewId(301L);
            return 1;
        });

        CrmSavedViewVO created = savedViewService.createView(deptDto);
        assertEquals(301L, created.getViewId());
        assertEquals("DEPT", created.getShareScope());
        assertEquals(20L, created.getDeptId());
        assertTrue(Boolean.TRUE.equals(created.getEditable()));
    }

    @Test
    void isolatesPrivateViewMutationStrictlyToOwner() {
        CrmSavedView othersPrivateView = new CrmSavedView();
        othersPrivateView.setViewId(401L);
        othersPrivateView.setTenantId(100000L);
        othersPrivateView.setObjectType("CUSTOMER");
        othersPrivateView.setViewName("同事个人视图");
        othersPrivateView.setViewType("TABLE");
        othersPrivateView.setShareScope(CrmMetadataConstants.SCOPE_PRIVATE);
        othersPrivateView.setOwnerId(999L);
        when(savedViewMapper.selectByTenantAndId(100000L, 401L)).thenReturn(othersPrivateView);

        // 即便拥有 crm:view:share 也不允许改删他人的 PRIVATE 个人视图
        UserContext.setPermissions(Set.of("crm:customer:list", "crm:view:manage", "crm:view:share"));

        CrmSavedViewSaveDTO editDto = baseViewDto("尝试篡改", "TABLE", null, "PRIVATE");
        ServiceException updateEx = assertThrows(ServiceException.class, () -> savedViewService.updateView(401L, editDto));
        assertEquals(ErrorCodeConstants.FORBIDDEN, updateEx.getCode());

        ServiceException deleteEx = assertThrows(ServiceException.class, () -> savedViewService.deleteView(401L));
        assertEquals(ErrorCodeConstants.FORBIDDEN, deleteEx.getCode());
    }

    @Test
    void switchesDefaultViewAtomicallyWithinScopeAndResolvesPriority() {
        CrmSavedView ownPrivate = new CrmSavedView();
        ownPrivate.setViewId(501L);
        ownPrivate.setTenantId(100000L);
        ownPrivate.setObjectType("CUSTOMER");
        ownPrivate.setViewName("我的预算看板");
        ownPrivate.setViewType("KANBAN");
        ownPrivate.setGroupByField("cf.deploy_mode");
        ownPrivate.setShareScope(CrmMetadataConstants.SCOPE_PRIVATE);
        ownPrivate.setOwnerId(101L);
        ownPrivate.setDeptId(20L);
        ownPrivate.setIsDefaultFlag(0);
        when(savedViewMapper.selectByTenantAndId(100000L, 501L)).thenReturn(ownPrivate);

        CrmSavedViewVO updated = savedViewService.setDefaultView(501L);
        assertTrue(Boolean.TRUE.equals(updated.getIsDefault()));
        verify(savedViewMapper).clearDefaultByScope(
                eq(100000L), eq("CUSTOMER"), eq("PRIVATE"), eq(101L), eq(20L), eq("sales_a"), any(LocalDateTime.class)
        );
        verify(savedViewMapper).markAsDefault(eq(100000L), eq(501L), eq("sales_a"), any(LocalDateTime.class));

        CrmSavedViewVO tenantDefault = new CrmSavedViewVO();
        tenantDefault.setViewId(601L);
        tenantDefault.setShareScope(CrmMetadataConstants.SCOPE_TENANT);
        tenantDefault.setIsDefault(Boolean.TRUE);

        CrmSavedViewVO deptDefault = new CrmSavedViewVO();
        deptDefault.setViewId(602L);
        deptDefault.setShareScope(CrmMetadataConstants.SCOPE_DEPT);
        deptDefault.setIsDefault(Boolean.TRUE);

        CrmSavedViewVO privateDefault = new CrmSavedViewVO();
        privateDefault.setViewId(603L);
        privateDefault.setShareScope(CrmMetadataConstants.SCOPE_PRIVATE);
        privateDefault.setIsDefault(Boolean.TRUE);

        assertEquals(603L, savedViewService.resolveDefaultViewId(Arrays.asList(tenantDefault, deptDefault, privateDefault)));
        assertEquals(602L, savedViewService.resolveDefaultViewId(Arrays.asList(tenantDefault, deptDefault)));
    }

    @Test
    void validatesKanbanGroupByFieldAndFilterDslWhitelist() {
        CrmSavedViewSaveDTO kanbanMissingGroup = baseViewDto("无分组看板", "KANBAN", "", "PRIVATE");
        ServiceException groupEx = assertThrows(ServiceException.class, () -> savedViewService.createView(kanbanMissingGroup));
        assertEquals(ErrorCodeConstants.BAD_REQUEST, groupEx.getCode());

        CrmSavedViewSaveDTO badFilterDto = baseViewDto("非法筛选视图", "TABLE", null, "PRIVATE");
        ViewFilterConditionDTO badCond = new ViewFilterConditionDTO();
        badCond.setFieldKey("annual_budget");
        badCond.setSource("CUSTOM");
        badCond.setOperator("SQL_INJECT");
        badCond.setValue("100");
        ViewFilterDslDTO dsl = new ViewFilterDslDTO();
        dsl.setLogic("AND");
        dsl.setConditions(Collections.singletonList(badCond));
        badFilterDto.setFilterDsl(dsl);

        ServiceException filterEx = assertThrows(ServiceException.class, () -> savedViewService.createView(badFilterDto));
        assertEquals(ErrorCodeConstants.BAD_REQUEST, filterEx.getCode());

        // 校验租户共享视图默认清理不带 dept 限制
        UserContext.setPermissions(Set.of("crm:customer:list", "crm:view:manage", "crm:view:share"));
        CrmSavedViewSaveDTO tenantDefaultDto = baseViewDto("全员默认视图", "TABLE", null, "TENANT");
        tenantDefaultDto.setIsDefault(Boolean.TRUE);
        UserContext.setDeptId(null);
        when(savedViewMapper.insertView(any(CrmSavedView.class))).thenAnswer(invocation -> {
            CrmSavedView v = invocation.getArgument(0);
            v.setViewId(701L);
            return 1;
        });
        CrmSavedViewVO createdTenant = savedViewService.createView(tenantDefaultDto);
        assertEquals(701L, createdTenant.getViewId());
        verify(savedViewMapper).clearDefaultByScope(
                eq(100000L), eq("CUSTOMER"), eq("TENANT"), eq(101L), isNull(), eq("sales_a"), any(LocalDateTime.class)
        );
    }

    private CrmSavedViewSaveDTO baseViewDto(String name, String viewType, String groupByField, String shareScope) {
        CrmSavedViewSaveDTO dto = new CrmSavedViewSaveDTO();
        dto.setObjectType("CUSTOMER");
        dto.setViewName(name);
        dto.setViewType(viewType);
        dto.setGroupByField(groupByField);
        dto.setShareScope(shareScope);
        return dto;
    }
}
