package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.crm.domain.vo.HrDeptSummaryVO;
import com.cloudflow.crm.domain.vo.HrEmployeeSummaryVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class RemoteHrFallbackFactory implements FallbackFactory<RemoteHrService> {

    @Override
    public RemoteHrService create(Throwable cause) {
        log.error("CRM 调用 HR 服务失败: {}", cause.getMessage());
        return new RemoteHrService() {
            @Override
            public R<HrEmployeeSummaryVO> getEmployee(Long employeeId) {
                log.error("HR 服务不可用，无法查询员工: employeeId={}", employeeId);
                return R.fail("HR 服务暂时不可用，无法查询员工信息");
            }

            @Override
            public R<HrEmployeeSummaryVO> getEmployeeByUserId(Long userId) {
                log.error("HR 服务不可用，无法按 userId 查询员工: userId={}", userId);
                return R.fail("HR 服务暂时不可用，无法查询员工信息");
            }

            @Override
            public R<List<HrEmployeeSummaryVO>> listEmployees(List<Long> ids) {
                log.error("HR 服务不可用，批量查询员工失败");
                return R.fail("HR 服务暂时不可用，无法批量查询员工");
            }

            @Override
            public R<List<HrEmployeeSummaryVO>> listEmployeesByUserIds(List<Long> userIds) {
                log.error("HR 服务不可用，按 userIds 批量查询员工失败");
                return R.fail("HR 服务暂时不可用，无法按用户ID查询员工");
            }

            @Override
            public R<List<HrDeptSummaryVO>> listDepartments(List<Long> ids) {
                log.error("HR 服务不可用，批量查询部门失败");
                return R.fail("HR 服务暂时不可用，无法查询部门信息");
            }
        };
    }
}
