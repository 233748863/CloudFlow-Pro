package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.WfCallbackDeadLetter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfCallbackDeadLetterMapper extends BaseMapper<WfCallbackDeadLetter> {

    Page<WfCallbackDeadLetter> selectDlqPage(Page<WfCallbackDeadLetter> page,
                                             @Param("status") String status,
                                             @Param("tenantId") Long tenantId);
}
