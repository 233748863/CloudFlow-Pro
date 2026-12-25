package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.BusinessRuleVersion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 业务规则版本 Mapper。
 */
@Mapper
public interface BusinessRuleVersionMapper extends BaseMapper<BusinessRuleVersion> {

    Page<BusinessRuleVersion> selectVersionPage(
            Page<BusinessRuleVersion> page,
            @Param("ruleId") Long ruleId,
            @Param("ruleCode") String ruleCode,
            @Param("status") String status);

    Integer selectMaxVersionNo(@Param("ruleId") Long ruleId);

    List<BusinessRuleVersion> selectPublishedByRule(@Param("tenantId") Long tenantId, @Param("ruleId") Long ruleId);

    int archiveOtherPublished(
            @Param("ruleId") Long ruleId,
            @Param("keepVersionId") Long keepVersionId,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);
}
