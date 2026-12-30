package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTalentReview;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

public interface HrTalentReviewMapper extends BaseMapper<HrTalentReview> {

    IPage<HrTalentReview> selectReviewPage(Page<HrTalentReview> page,
                                           @Param("tenantId") Long tenantId,
                                           @Param("keyword") String keyword,
                                           @Param("status") String status,
                                           @Param("reviewYear") Integer reviewYear,
                                           @Param("cycleType") String cycleType,
                                           @Param("scopeType") String scopeType,
                                           @Param("ownerId") Long ownerId);

    int markPublishedAt(@Param("tenantId") Long tenantId,
                        @Param("id") Long id,
                        @Param("publishTime") LocalDateTime publishTime,
                        @Param("updateTime") LocalDateTime updateTime);

    int updatePerformanceSnapshot(@Param("tenantId") Long tenantId,
                                  @Param("id") Long id,
                                  @Param("sourceObjectiveId") Long sourceObjectiveId,
                                  @Param("updateTime") LocalDateTime updateTime);

    int updateStatus(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("status") String status,
                     @Param("updateTime") LocalDateTime updateTime);

    int bindProcessInstanceIdIfEmpty(@Param("tenantId") Long tenantId,
                                     @Param("id") Long id,
                                     @Param("processInstanceId") String processInstanceId,
                                     @Param("updateTime") LocalDateTime updateTime);
}
