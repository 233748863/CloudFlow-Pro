package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.FrontendErrorLog;
import com.cloudflow.oa.domain.vo.FrontendErrorTraceVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 前端错误日志 Mapper 接口
 */
@Mapper
public interface FrontendErrorLogMapper extends BaseMapper<FrontendErrorLog> {

    Page<FrontendErrorTraceVO> selectByTraceIdPage(Page<FrontendErrorTraceVO> page,
                                                   @Param("tenantId") Long tenantId,
                                                   @Param("traceId") String traceId);
}
