package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaSealHandoverLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用印交接日志 Mapper。
 */
@Mapper
public interface OaSealHandoverLogMapper extends BaseMapper<OaSealHandoverLog> {

    List<OaSealHandoverLog> selectByApplicationId(@Param("applicationId") Long applicationId);
}
