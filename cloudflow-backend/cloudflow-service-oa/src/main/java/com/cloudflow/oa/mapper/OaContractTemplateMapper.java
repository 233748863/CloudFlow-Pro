package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaContractTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaContractTemplateMapper extends BaseMapper<OaContractTemplate> {

    OaContractTemplate selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    record Usage(Long templateId, long usageCount) { }

    List<Usage> usageCounts(@Param("tenantId") Long tenantId, @Param("ids") List<Long> ids);
}
