package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrExamAttempt;
import org.apache.ibatis.annotations.Param;

public interface HrExamAttemptMapper extends BaseMapper<HrExamAttempt> {

    IPage<HrExamAttempt> selectAttemptPage(Page<HrExamAttempt> page,
                                           @Param("tenantId") Long tenantId,
                                           @Param("paperId") Long paperId,
                                           @Param("sessionId") Long sessionId,
                                           @Param("employeeId") Long employeeId,
                                           @Param("status") String status);
}
