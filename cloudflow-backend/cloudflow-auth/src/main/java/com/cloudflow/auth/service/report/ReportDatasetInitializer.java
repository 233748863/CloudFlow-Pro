package com.cloudflow.auth.service.report;

import com.cloudflow.auth.mapper.SysTenantMapper;
import com.cloudflow.common.tenant.TenantBroker;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ReportDatasetInitializer implements ApplicationRunner {
    private final SysTenantMapper tenants;
    private final ReportDatasetRegistration registrations;

    @Override
    public void run(ApplicationArguments arguments) {
        List<Long> tenantIds = TenantBroker.applyWithoutTenant(ignored -> tenants.selectAllExistingTenantIds());
        for (Long tenantId : tenantIds) {
            TenantBroker.runAs(tenantId, registrations::registerTenant);
        }
    }
}
