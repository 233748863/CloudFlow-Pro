package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrBenefitRequest;
import com.cloudflow.hr.domain.entity.HrEmployeeBenefit;
import com.cloudflow.hr.domain.entity.HrMallOrder;
import com.cloudflow.hr.domain.vo.benefit.HrBenefitMineVO;
import com.cloudflow.hr.domain.vo.benefit.HrBenefitRequestVO;
import com.cloudflow.hr.domain.vo.benefit.HrEmployeeBenefitVO;
import com.cloudflow.hr.domain.vo.benefit.HrMallOrderVO;
import com.cloudflow.hr.mapper.HrBenefitRequestMapper;
import com.cloudflow.hr.mapper.HrEmployeeBenefitMapper;
import com.cloudflow.hr.mapper.HrMallOrderMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.IHrBenefitMineService;
import com.cloudflow.hr.service.IHrPointAccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrBenefitMineServiceImpl implements IHrBenefitMineService {

    private final HrEmployeeBenefitMapper employeeBenefitMapper;
    private final HrBenefitRequestMapper requestMapper;
    private final HrMallOrderMapper orderMapper;
    private final IHrPointAccountService pointAccountService;
    private final HrDomainGuardService guardService;
    private final HrEssSupport essSupport;
    private final ObjectMapper objectMapper;

    @Override
    public HrBenefitMineVO loadMineSummary() {
        Long employeeId = essSupport.currentEmployeeId();
        Long tenantId = guardService.currentTenantId();

        HrBenefitMineVO result = new HrBenefitMineVO();

        List<HrEmployeeBenefit> benefits = employeeBenefitMapper.selectEmployeeBenefitList(tenantId, employeeId, null);
        result.setActiveBenefits(toVOList(benefits.size() > 50 ? benefits.subList(0, 50) : benefits, HrEmployeeBenefitVO.class));

        result.setPointAccount(pointAccountService.getEmployeeAccount(employeeId));

        QueryWrapper<HrMallOrder> orderQw = new QueryWrapper<>();
        orderQw.eq("tenant_id", tenantId).eq("employee_id", employeeId).eq("deleted", 0)
                .in("status", Arrays.asList("PENDING", "APPROVING", "APPROVED", "SHIPPED"))
                .orderByDesc("create_time");
        List<HrMallOrder> orders = orderMapper.selectPage(new Page<>(1, 20, false), orderQw).getRecords();
        result.setInFlightOrders(toVOList(orders, HrMallOrderVO.class));

        List<HrBenefitRequest> requests = requestMapper.selectRequestPage(
                new Page<>(1, 20, false), tenantId, null, employeeId, null, null, null).getRecords();
        result.setRecentRequests(toVOList(requests, HrBenefitRequestVO.class));

        return result;
    }

    private <S, T> List<T> toVOList(List<S> rows, Class<T> targetClass) {
        if (rows == null || rows.isEmpty()) {
            return new ArrayList<>();
        }
        List<T> result = new ArrayList<>(rows.size());
        for (S row : rows) {
            result.add(objectMapper.convertValue(row, targetClass));
        }
        return result;
    }
}
