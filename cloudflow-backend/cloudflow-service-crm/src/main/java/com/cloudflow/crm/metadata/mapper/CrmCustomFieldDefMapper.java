package com.cloudflow.crm.metadata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.metadata.entity.CrmCustomFieldDef;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 对象自定义字段元数据定义 Mapper（100% SQL 位于 MyBatis XML）。
 */
@Mapper
public interface CrmCustomFieldDefMapper extends BaseMapper<CrmCustomFieldDef> {

    CrmCustomFieldDef selectByTenantAndId(@Param("tenantId") Long tenantId,
                                          @Param("fieldId") Long fieldId);

    CrmCustomFieldDef selectByTenantObjectAndKey(@Param("tenantId") Long tenantId,
                                                 @Param("objectType") String objectType,
                                                 @Param("fieldKey") String fieldKey);

    List<CrmCustomFieldDef> selectListByObject(@Param("tenantId") Long tenantId,
                                               @Param("objectType") String objectType,
                                               @Param("includeDisabled") boolean includeDisabled);

    int countActiveByTenantAndObject(@Param("tenantId") Long tenantId,
                                     @Param("objectType") String objectType);

    int insertDef(@Param("entity") CrmCustomFieldDef entity);

    int updateDef(@Param("entity") CrmCustomFieldDef entity);

    int updateStatus(@Param("tenantId") Long tenantId,
                     @Param("fieldId") Long fieldId,
                     @Param("status") String status,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    int deleteTombstoneByKey(@Param("tenantId") Long tenantId,
                             @Param("objectType") String objectType,
                             @Param("fieldKey") String fieldKey);

    int softDeleteById(@Param("tenantId") Long tenantId,
                       @Param("fieldId") Long fieldId,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);
}
