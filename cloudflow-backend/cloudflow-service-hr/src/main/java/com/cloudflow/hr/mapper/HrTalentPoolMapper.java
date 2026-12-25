package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTalentPool;
import org.apache.ibatis.annotations.Param;

public interface HrTalentPoolMapper extends BaseMapper<HrTalentPool> {

    IPage<HrTalentPool> selectPoolPage(Page<HrTalentPool> page,
                                       @Param("tenantId") Long tenantId,
                                       @Param("keyword") String keyword,
                                       @Param("poolType") String poolType,
                                       @Param("status") String status,
                                       @Param("ownerId") Long ownerId);

    HrTalentPool selectByPoolNo(@Param("tenantId") Long tenantId,
                                @Param("poolNo") String poolNo);
}
