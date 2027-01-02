package com.cloudflow.auth.saas.job;

import com.cloudflow.auth.saas.service.TenantUsageMeteringService;
import com.cloudflow.common.job.annotation.JobHandler;
import com.cloudflow.common.job.model.JobResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 租户六维资源用量每日定时汇总与配额预警任务。
 */
@Component
@RequiredArgsConstructor
public class TenantUsageMeteringJob {

    private final TenantUsageMeteringService meteringService;

    @JobHandler(value = "tenantUsageMeteringJob", desc = "每日聚合租户六维资源用量与配额预警")
    public JobResult execute() {
        int processed = meteringService.aggregateAllActiveTenants(LocalDate.now());
        return JobResult.success(processed, "六维用量聚合完成，处理活跃租户数=" + processed);
    }
}
