package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTrainingCategory;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTrainingCategoryMapper extends BaseMapper<HrTrainingCategory> {

    List<HrTrainingCategory> selectCategoryList(@Param("tenantId") Long tenantId,
                                                @Param("keyword") String keyword,
                                                @Param("status") String status);
}
