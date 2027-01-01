package com.cloudflow.crm.metadata.service;

import com.cloudflow.crm.metadata.constant.CrmMetadataConstants;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldDefVO;
import com.cloudflow.crm.metadata.vo.CrmSavedViewVO;
import com.cloudflow.crm.metadata.vo.CrmWorkspaceMetadataVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CRM 对象工作台元数据与多视图聚合服务。
 */
@Service
@RequiredArgsConstructor
public class CrmWorkspaceMetadataService {

    private final CrmCustomFieldDefService fieldDefService;
    private final CrmSavedViewService savedViewService;
    private final CrmMetadataSecurityHelper securityHelper;

    public CrmWorkspaceMetadataVO getWorkspaceMetadata(String objectType) {
        String normalizedObject = securityHelper.normalizeObjectType(objectType);
        securityHelper.requireObjectReadPermission(normalizedObject);

        List<CrmCustomFieldDefVO> activeFields = fieldDefService.listFields(normalizedObject, false);
        List<CrmSavedViewVO> visibleViews = savedViewService.listVisibleViews(normalizedObject);

        CrmWorkspaceMetadataVO vo = new CrmWorkspaceMetadataVO();
        vo.setObjectType(normalizedObject);
        vo.setMaxFieldsLimit(CrmMetadataConstants.MAX_ACTIVE_FIELDS_PER_OBJECT);
        vo.setActiveFieldCount(activeFields.size());
        vo.setCanManageFields(securityHelper.canManageFields());
        vo.setCanManageViews(securityHelper.canManageViews());
        vo.setCanShareViews(securityHelper.canShareViews());
        vo.setFields(activeFields);
        vo.setViews(visibleViews);
        vo.setDefaultViewId(savedViewService.resolveDefaultViewId(visibleViews));
        return vo;
    }
}
