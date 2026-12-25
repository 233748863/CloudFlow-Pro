package com.cloudflow.hr.client;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.hr.service.HrAdvanceApplicationRules.PublishedRule;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "cloudflow-auth", contextId = "hrAdvanceRuleClient", path = "/inner/auth/rules")
public interface HrAdvanceRuleClient {
    @GetMapping("/published/hr-advance")
    R<List<PublishedRule>> policy(@RequestParam("payrollDeduction") boolean payrollDeduction);
}
