package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTaxSlab;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTaxSlabMapper extends BaseMapper<HrTaxSlab> {

    List<HrTaxSlab> selectSlabList(@Param("tenantId") Long tenantId,
                                   @Param("status") String status,
                                   @Param("region") String region);
}
