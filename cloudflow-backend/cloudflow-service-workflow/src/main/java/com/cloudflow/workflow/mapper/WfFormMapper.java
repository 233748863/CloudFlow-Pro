package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dto.form.FormDtos;
import com.cloudflow.workflow.domain.entity.WfForm;
import com.cloudflow.workflow.domain.vo.form.FormVos;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfFormMapper extends BaseMapper<WfForm> {
    WfForm selectByTenantAndId(@Param("tenantId") Long tenantId, @Param("formId") String formId);
    WfForm selectByTenantAndKey(@Param("tenantId") Long tenantId, @Param("formKey") String formKey);
    IPage<FormVos.FormItemVO> selectFormPage(Page<FormVos.FormItemVO> page,
                                             @Param("tenantId") Long tenantId,
                                             @Param("q") FormDtos.FormQuery query);
    FormVos.FormSummaryStatsVO selectSummaryStats(@Param("tenantId") Long tenantId);
}
