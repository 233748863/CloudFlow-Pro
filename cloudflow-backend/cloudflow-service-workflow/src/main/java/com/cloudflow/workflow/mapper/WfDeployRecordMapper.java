package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfDeployRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfDeployRecordMapper extends BaseMapper<WfDeployRecord> {

    int deleteByProcessDefId(@Param("processDefId") String processDefId);
}
