package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.hr.domain.entity.HrWorkInjury;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrWorkInjuryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** 工伤主记录及子记录统一通过案件中的员工确定访问范围。 */
@Component
@RequiredArgsConstructor
public class HrWorkInjuryAccess {

    private final HrWorkInjuryMapper injuries;
    private final HrRuleSupport support;

    public HrWorkInjury require(Long injuryId) {
        return require(injuryId, false);
    }

    public HrWorkInjury requireForUpdate(Long injuryId) {
        return require(injuryId, true);
    }

    private HrWorkInjury require(Long injuryId, boolean forUpdate) {
        HrWorkInjury injury;
        if (forUpdate) {
            injury = injuries.selectForUpdate(HrRuleSupport.tenantId(), injuryId);
        } else {
            LambdaQueryWrapper<HrWorkInjury> query = new LambdaQueryWrapper<HrWorkInjury>()
                    .eq(HrWorkInjury::getTenantId, HrRuleSupport.tenantId())
                    .eq(HrWorkInjury::getDeleted, 0)
                    .eq(HrWorkInjury::getId, injuryId);
            injury = injuries.selectOne(query);
        }
        if (injury == null) {
            throw new HrBusinessException("WORK_INJURY_NOT_FOUND", "工伤记录不存在");
        }
        support.assertEmployeeScope(injury.getEmployeeId());
        return injury;
    }

    public Page<HrWorkInjury> selectScopedPage(long pageNum,
                                               long pageSize,
                                               Long employeeId,
                                               String status,
                                               String injuryLevel,
                                               String keyword) {
        Integer dsType = UserContext.getUserId() == null ? 0 : UserContext.getDsType();
        Long dsDeptId = UserContext.getDeptId();
        List<Long> dsDeptIds = UserContext.getDsDeptIds();
        Long dsUserId = UserContext.getUserId();
        return injuries.selectScopedPage(
                new Page<>(pageNum, pageSize),
                HrRuleSupport.tenantId(),
                employeeId,
                status,
                injuryLevel,
                keyword,
                dsType,
                dsDeptId,
                dsDeptIds,
                dsUserId);
    }
}
