package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTrainingSession;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface HrTrainingSessionMapper extends BaseMapper<HrTrainingSession> {

    /**
     * 报名审批通过时累加班次的实报名数。容量校验在报名入口已完成，回调阶段仅做无条件 +1。
     */
    int incrementEnrolledCount(@Param("sessionId") Long sessionId, @Param("tenantId") Long tenantId);

    IPage<HrTrainingSession> selectSessionPage(Page<HrTrainingSession> page,
                                               @Param("tenantId") Long tenantId,
                                               @Param("planId") Long planId,
                                               @Param("courseId") Long courseId,
                                               @Param("status") String status,
                                               @Param("keyword") String keyword);

    List<HrTrainingSession> selectActiveByIds(@Param("ids") Collection<Long> ids);

    int updateStatus(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("status") String status,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);
}
