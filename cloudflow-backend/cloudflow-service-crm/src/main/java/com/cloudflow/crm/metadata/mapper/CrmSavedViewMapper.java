package com.cloudflow.crm.metadata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.metadata.entity.CrmSavedView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 对象可保存共享多视图配置 Mapper（100% SQL 位于 MyBatis XML）。
 */
@Mapper
public interface CrmSavedViewMapper extends BaseMapper<CrmSavedView> {

    CrmSavedView selectByTenantAndId(@Param("tenantId") Long tenantId,
                                     @Param("viewId") Long viewId);

    List<CrmSavedView> selectVisibleViews(@Param("tenantId") Long tenantId,
                                          @Param("objectType") String objectType,
                                          @Param("userId") Long userId,
                                          @Param("deptId") Long deptId);

    int insertView(@Param("entity") CrmSavedView entity);

    int updateView(@Param("entity") CrmSavedView entity);

    int clearDefaultByScope(@Param("tenantId") Long tenantId,
                            @Param("objectType") String objectType,
                            @Param("shareScope") String shareScope,
                            @Param("ownerId") Long ownerId,
                            @Param("deptId") Long deptId,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);

    int markAsDefault(@Param("tenantId") Long tenantId,
                      @Param("viewId") Long viewId,
                      @Param("updateBy") String updateBy,
                      @Param("updateTime") LocalDateTime updateTime);

    int softDeleteById(@Param("tenantId") Long tenantId,
                       @Param("viewId") Long viewId,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);
}
