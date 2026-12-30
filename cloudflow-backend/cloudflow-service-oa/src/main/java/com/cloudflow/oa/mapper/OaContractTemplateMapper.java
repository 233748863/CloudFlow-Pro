package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaContractTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaContractTemplateMapper extends BaseMapper<OaContractTemplate> {

    OaContractTemplate selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    Page<OaContractTemplate> selectTemplatePage(Page<OaContractTemplate> page,
                                                @Param("keyword") String keyword,
                                                @Param("category") String category,
                                                @Param("status") String status);

    List<OaContractTemplate> selectActiveList(@Param("category") String category);

    int softDeleteByVersion(@Param("id") Long id,
                            @Param("tenantId") Long tenantId,
                            @Param("version") Integer version,
                            @Param("nextVersion") Integer nextVersion,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);

    record Usage(Long templateId, long usageCount) { }

    List<Usage> usageCounts(@Param("tenantId") Long tenantId, @Param("ids") List<Long> ids);
}
