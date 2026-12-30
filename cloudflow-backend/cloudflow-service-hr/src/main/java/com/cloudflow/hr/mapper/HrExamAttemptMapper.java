package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrExamAttempt;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface HrExamAttemptMapper extends BaseMapper<HrExamAttempt> {

    IPage<HrExamAttempt> selectAttemptPage(Page<HrExamAttempt> page,
                                           @Param("tenantId") Long tenantId,
                                           @Param("paperId") Long paperId,
                                           @Param("sessionId") Long sessionId,
                                           @Param("employeeId") Long employeeId,
                                           @Param("status") String status);

    List<HrExamAttempt> selectByIds(@Param("tenantId") Long tenantId,
                                    @Param("ids") Collection<Long> ids);

    int submitAttempt(@Param("tenantId") Long tenantId,
                      @Param("id") Long id,
                      @Param("attempt") HrExamAttempt attempt,
                      @Param("submitTime") LocalDateTime submitTime,
                      @Param("score") BigDecimal score,
                      @Param("passFlag") Boolean passFlag,
                      @Param("status") String status,
                      @Param("updateTime") LocalDateTime updateTime);

    int gradeAttempt(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("score") BigDecimal score,
                     @Param("passFlag") Boolean passFlag,
                     @Param("updateTime") LocalDateTime updateTime);
}
