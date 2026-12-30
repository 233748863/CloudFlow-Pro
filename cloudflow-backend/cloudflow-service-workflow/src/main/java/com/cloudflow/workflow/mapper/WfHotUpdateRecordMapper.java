package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfHotUpdateRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface WfHotUpdateRecordMapper extends BaseMapper<WfHotUpdateRecord> {

    List<WfHotUpdateRecord> selectByProcessKeyDesc(@Param("processKey") String processKey);
}
