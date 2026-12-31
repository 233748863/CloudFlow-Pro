package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfSequence;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfSequenceMapper extends BaseMapper<WfSequence> {
    WfSequence selectForUpdate(@Param("tenantId") Long tenantId,
                               @Param("seqKey") String seqKey,
                               @Param("periodKey") String periodKey);
    int incrementValue(@Param("id") Long id);
}
