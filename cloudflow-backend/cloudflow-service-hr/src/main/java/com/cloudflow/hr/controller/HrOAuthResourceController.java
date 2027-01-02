package com.cloudflow.hr.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.security.oauth2.OAuthFailure;
import com.cloudflow.common.security.oauth2.OAuthIdentity;
import com.cloudflow.common.security.oauth2.OAuthResourceContext;
import com.cloudflow.common.security.oauth2.OAuthResources;
import com.cloudflow.hr.client.HrOAuthVerificationClient;
import com.cloudflow.hr.domain.dto.employee.HrEmployeeCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.service.HrEmployeeReadScope;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * HR 开放平台 OAuth2 受限只读员工名录内部控制器（仅暴露脱敏组织字段，严禁输出薪资/证件/手机号）。
 */
@RestController
@RequestMapping("/inner/hr/oauth2")
@RequiredArgsConstructor
public class HrOAuthResourceController {

    private final HrOAuthVerificationClient verifier;
    private final HrEmployeeMapper employeeMapper;

    @PostMapping("/employees/query")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "第三方查询HR员工脱敏名录", logParams = false)
    public R<PageResult<OAuthResources.EmployeeDirectoryItem>> queryEmployees(@RequestBody OAuthResources.EmployeeQuery request) {
        if (request == null || request.pageNum() < 1 || request.pageSize() < 1 || request.pageSize() > 100) {
            throw OAuthFailure.invalid("员工分页参数不合法");
        }
        R<OAuthIdentity> verified = verifier.verify(new OAuthResources.Verification(request.tokenHash()));
        if (verified == null || !verified.isSuccess() || verified.getData() == null
                || !request.tokenHash().equals(verified.getData().tokenHash())) {
            throw OAuthFailure.unauthenticated();
        }
        OAuthIdentity identity = verified.getData();
        return OAuthResourceContext.read(identity, "hr.employee.read", () -> {
            HrEmployeeCommonQueryDTO query = new HrEmployeeCommonQueryDTO();
            if (request.keyword() != null && !request.keyword().isBlank()) {
                query.setKeyword(request.keyword().trim());
            }
            HrEmployeeReadScope scope = HrEmployeeReadScope.from(
                    false,
                    identity.dsType(),
                    identity.userId(),
                    "oauth2:" + identity.userId(),
                    new ArrayList<>(identity.deptIds()));
            Page<HrEmployee> page = employeeMapper.selectScopedPage(
                    new Page<>(request.pageNum(), request.pageSize()), identity.tenantId(), query, scope);
            List<OAuthResources.EmployeeDirectoryItem> rows = page.getRecords() == null ? List.of()
                    : page.getRecords().stream()
                    .map(e -> new OAuthResources.EmployeeDirectoryItem(
                            e.getId(),
                            e.getEmployeeNo(),
                            e.getName(),
                            e.getDeptId() == null ? null : String.valueOf(e.getDeptId()),
                            e.getEmployeeType(),
                            e.getEmployeeStatus(),
                            e.getHireDate()))
                    .toList();
            return R.ok(new PageResult<>(rows, page.getTotal(), page.getCurrent(), page.getSize()));
        });
    }
}
