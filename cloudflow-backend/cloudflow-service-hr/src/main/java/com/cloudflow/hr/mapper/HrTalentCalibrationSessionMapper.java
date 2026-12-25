package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTalentCalibrationSession;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTalentCalibrationSessionMapper extends BaseMapper<HrTalentCalibrationSession> {

    IPage<HrTalentCalibrationSession> selectByReviewPage(Page<HrTalentCalibrationSession> page,
                                                         @Param("tenantId") Long tenantId,
                                                         @Param("reviewId") Long reviewId);

    List<HrTalentCalibrationSession> selectByCycleIdOrderAsc(@Param("tenantId") Long tenantId,
                                                             @Param("cycleId") Long cycleId);
}
