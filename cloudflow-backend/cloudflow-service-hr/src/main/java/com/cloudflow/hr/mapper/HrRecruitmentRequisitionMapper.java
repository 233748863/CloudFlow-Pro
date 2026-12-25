package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.dto.recruitment.HrRecruitmentCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrRecruitmentRequisition;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

public interface HrRecruitmentRequisitionMapper extends BaseMapper<HrRecruitmentRequisition> {

    Page<HrRecruitmentRequisition> selectPageByCondition(Page<HrRecruitmentRequisition> page,
                                                         @Param("tenantId") Long tenantId,
                                                         @Param("query") HrRecruitmentCommonQueryDTO query);

    HrRecruitmentRequisition selectScopedById(@Param("tenantId") Long tenantId,
                                              @Param("id") Long id);

    int incrementHiredCount(@Param("tenantId") Long tenantId,
                            @Param("id") Long id,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);
}
