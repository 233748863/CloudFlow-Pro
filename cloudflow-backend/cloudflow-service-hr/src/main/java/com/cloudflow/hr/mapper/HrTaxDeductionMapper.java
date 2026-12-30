package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTaxDeduction;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HrTaxDeductionMapper extends BaseMapper<HrTaxDeduction> {

    List<HrTaxDeduction> selectTaxDeductionList(@Param("tenantId") Long tenantId,
                                                @Param("employeeId") Long employeeId,
                                                @Param("status") String status);

    List<HrTaxDeduction> selectActiveApplicable(@Param("tenantId") Long tenantId,
                                                @Param("employeeId") Long employeeId,
                                                @Param("monthStart") LocalDate monthStart,
                                                @Param("monthEnd") LocalDate monthEnd,
                                                @Param("declareStatuses") List<String> declareStatuses);

    int updateDeclaration(@Param("id") Long id,
                          @Param("tenantId") Long tenantId,
                          @Param("employeeId") Long employeeId,
                          @Param("row") HrTaxDeduction row);
}
