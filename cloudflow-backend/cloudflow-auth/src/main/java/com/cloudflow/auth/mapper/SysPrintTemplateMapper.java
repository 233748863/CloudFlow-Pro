package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysPrintTemplate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysPrintTemplateMapper extends BaseMapper<SysPrintTemplate> {

    long countCode(@Param("tenantId") Long tenantId, @Param("code") String code, @Param("id") Long id);

    /** 锁住已有租户行，空模板集合也能串行化默认模板切换。 */
    Long lockTenant(@Param("tenantId") Long tenantId);

    int clearOtherDefaults(@Param("tenantId") Long tenantId,
                           @Param("bizType") String bizType,
                           @Param("templateId") Long templateId,
                           @Param("operator") String operator);

    Page<SysPrintTemplate> selectTemplatePage(
            Page<SysPrintTemplate> page,
            @Param("tenantId") Long tenantId,
            @Param("templateCode") String templateCode,
            @Param("bizType") String bizType,
            @Param("status") String status);

    List<SysPrintTemplate> selectEnabledOptionsByBizType(
            @Param("tenantId") Long tenantId,
            @Param("bizType") String bizType);

    List<SysPrintTemplate> selectEnabledForPrint(
            @Param("tenantId") Long tenantId,
            @Param("bizType") String bizType,
            @Param("templateCode") String templateCode);

    SysPrintTemplate selectByIdAndTenant(
            @Param("tenantId") Long tenantId,
            @Param("templateId") Long templateId);

    int updateByIdTenantAndVersion(
            @Param("template") SysPrintTemplate template,
            @Param("tenantId") Long tenantId,
            @Param("expectedVersion") Integer expectedVersion);

    int softDeleteByIdTenantAndVersion(
            @Param("templateId") Long templateId,
            @Param("tenantId") Long tenantId,
            @Param("expectedVersion") Integer expectedVersion,
            @Param("nextVersion") Integer nextVersion,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);
}
