package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrCompGrade;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrCompGradeMapper extends BaseMapper<HrCompGrade> {

    List<HrCompGrade> selectGradeList(@Param("tenantId") Long tenantId,
                                      @Param("keyword") String keyword,
                                      @Param("status") Integer status);

    HrCompGrade selectFirstActiveByLevelId(@Param("tenantId") Long tenantId,
                                           @Param("levelId") Long levelId);

    HrCompGrade selectActiveById(@Param("tenantId") Long tenantId,
                                 @Param("id") Long id);
}
