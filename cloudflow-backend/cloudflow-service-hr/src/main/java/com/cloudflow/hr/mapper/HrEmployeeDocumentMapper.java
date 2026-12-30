package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrEmployeeDocument;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrEmployeeDocumentMapper extends BaseMapper<HrEmployeeDocument> {

    HrEmployeeDocument selectScopedById(@Param("tenantId") Long tenantId,
                                        @Param("id") Long id);

    List<HrEmployeeDocument> selectByEmployee(@Param("tenantId") Long tenantId,
                                              @Param("employeeId") Long employeeId);
}
