package com.cloudflow.hr.mapper;

import com.cloudflow.hr.domain.vo.HrApprovalJobLevelVO;
import com.cloudflow.hr.domain.vo.HrDeptSummaryVO;
import com.cloudflow.hr.domain.vo.HrEmployeeSummaryVO;
import com.cloudflow.hr.domain.vo.HrReferenceEmployeeVO;
import com.cloudflow.hr.domain.vo.HrReferencePositionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

@Mapper
public interface HrDirectoryMapper {

    List<HrApprovalJobLevelVO> listApprovalJobLevels(@Param("tenantId") long tenantId,
                                                     @Param("userIds") Collection<Long> userIds);

    HrEmployeeSummaryVO findEmployee(@Param("tenantId") long tenantId, @Param("employeeId") Long employeeId);

    HrEmployeeSummaryVO findEmployeeByUserId(@Param("tenantId") long tenantId, @Param("userId") Long userId);

    List<HrEmployeeSummaryVO> listEmployees(@Param("tenantId") long tenantId, @Param("ids") Collection<Long> ids);

    List<HrEmployeeSummaryVO> listEmployeesByUserIds(@Param("tenantId") long tenantId, @Param("userIds") Collection<Long> userIds);

    List<HrReferenceEmployeeVO> listReferenceEmployees(@Param("tenantId") long tenantId,
                                                       @Param("onlyActive") boolean onlyActive,
                                                       @Param("employeeId") Long employeeId);

    List<HrReferencePositionVO> listReferencePositions(@Param("tenantId") long tenantId,
                                                       @Param("onlyActive") boolean onlyActive,
                                                       @Param("positionId") Long positionId);
}
