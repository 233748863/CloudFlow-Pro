package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTalentReviewParticipant;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTalentReviewParticipantMapper extends BaseMapper<HrTalentReviewParticipant> {

    List<HrTalentReviewParticipant> selectByReview(@Param("tenantId") Long tenantId,
                                                   @Param("reviewId") Long reviewId);

    HrTalentReviewParticipant selectByReviewAndEmployee(@Param("tenantId") Long tenantId,
                                                        @Param("reviewId") Long reviewId,
                                                        @Param("employeeId") Long employeeId);

    long countByReviewAndEmployee(@Param("tenantId") Long tenantId,
                                  @Param("reviewId") Long reviewId,
                                  @Param("employeeId") Long employeeId);

    List<HrTalentReviewParticipant> selectHiPosByReview(@Param("tenantId") Long tenantId,
                                                        @Param("reviewId") Long reviewId);
}
