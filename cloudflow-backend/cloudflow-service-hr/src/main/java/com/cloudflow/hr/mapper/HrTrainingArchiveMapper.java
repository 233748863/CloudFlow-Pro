package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTrainingArchive;
import org.apache.ibatis.annotations.Param;

public interface HrTrainingArchiveMapper extends BaseMapper<HrTrainingArchive> {

    HrTrainingArchive selectByEmployee(@Param("tenantId") Long tenantId,
                                       @Param("employeeId") Long employeeId);
}
