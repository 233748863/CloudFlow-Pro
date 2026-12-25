package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrPosition;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrPositionMapper extends BaseMapper<HrPosition> {

    List<HrPosition> selectFiltered(@Param("tenantId") Long tenantId,
                                    @Param("keyword") String keyword,
                                    @Param("familyId") Long familyId,
                                    @Param("levelId") Long levelId,
                                    @Param("status") Integer status);

    Page<HrPosition> selectActivePageOrderAsc(Page<HrPosition> page,
                                              @Param("tenantId") Long tenantId,
                                              @Param("keyword") String keyword);
}
