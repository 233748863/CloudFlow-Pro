package com.cloudflow.auth.automation;

import com.cloudflow.auth.automation.dto.AutoConditionItemDTO;
import com.cloudflow.auth.automation.dto.AutoFlowStepDTO;
import com.cloudflow.auth.automation.engine.AutoConditionEvaluator;
import com.cloudflow.auth.automation.engine.AutoExecutionContext;
import com.cloudflow.auth.automation.engine.AutoExecutionEngine;
import com.cloudflow.auth.automation.engine.AutoLoopGuard;
import com.cloudflow.auth.automation.engine.AutoLoopGuardDecision;
import com.cloudflow.auth.automation.engine.AutoTemplateInterpolator;
import com.cloudflow.auth.automation.entity.SysAutoRule;
import com.cloudflow.auth.automation.entity.SysAutoRun;
import com.cloudflow.auth.automation.entity.SysAutoRunStep;
import com.cloudflow.auth.automation.mapper.SysAutoRuleMapper;
import com.cloudflow.auth.automation.mapper.SysAutoRunMapper;
import com.cloudflow.auth.automation.mapper.SysAutoRunStepMapper;
import com.cloudflow.auth.webhook.security.SafeOutboundUrlValidator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutomationLoopGuardAndEngineTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void loopGuardEnforcesMaxCascadeDepthFiveAndReentryBlock() {
        AutoExecutionContext depthFive = new AutoExecutionContext("trace-depth-5", 5, Set.of(1L, 2L));
        AutoLoopGuardDecision allowedAtFive = AutoLoopGuard.evaluate(3L, depthFive);
        assertTrue(allowedAtFive.allowed());

        AutoExecutionContext depthSix = depthFive.nextCascade(3L);
        assertEquals(6, depthSix.getCascadeDepth());
        AutoLoopGuardDecision blockedAtSix = AutoLoopGuard.evaluate(4L, depthSix);
        assertFalse(blockedAtSix.allowed());
        assertNotNull(blockedAtSix.reason());
        assertTrue(blockedAtSix.reason().contains("5"));

        AutoLoopGuardDecision reentryBlocked = AutoLoopGuard.evaluate(1L, depthFive);
        assertFalse(reentryBlocked.allowed());
        assertNotNull(reentryBlocked.reason());
        assertTrue(reentryBlocked.reason().contains("重入"));
    }

    @Test
    void mutualCyclicRulesImmediatelyTripLoopBlockedWithoutInfiniteRecursion() throws Exception {
        InMemoryAutomationStore store = new InMemoryAutomationStore();
        SysAutoRule ruleA = buildRule(101L, "RULE_A", "crm.opportunity.won", "oa.contract.signed");
        SysAutoRule ruleB = buildRule(102L, "RULE_B", "oa.contract.signed", "crm.opportunity.won");
        store.addRule(ruleA);
        store.addRule(ruleB);

        AutoExecutionEngine engine = createEngine(store);
        List<SysAutoRun> rootRuns = engine.dispatchDomainEvent(
                100000L,
                "crm.opportunity.won",
                "evt-cycle-1",
                "{\"customerName\":\"星云科技\",\"amount\":600000}",
                AutoExecutionContext.root(),
                true,
                "tester");

        assertEquals(1, rootRuns.size());
        assertEquals("SUCCESS", rootRuns.get(0).getStatus());
        // 触发顺序：RULE_A(depth=0, SUCCESS) -> RULE_B(depth=1, SUCCESS) -> RULE_A(depth=2, LOOP_BLOCKED)
        assertEquals(3, store.runs.size());
        SysAutoRun thirdRun = store.runs.get(2);
        assertEquals(101L, thirdRun.getRuleId());
        assertEquals(2, thirdRun.getCascadeDepth());
        assertEquals("LOOP_BLOCKED", thirdRun.getStatus());
        assertTrue(thirdRun.getErrorMessage().contains("重入"));
    }

    @Test
    void sevenStepCascadeChainStopsAtDepthSix() throws Exception {
        InMemoryAutomationStore store = new InMemoryAutomationStore();
        for (int i = 1; i <= 7; i++) {
            String triggerEvent = "test.chain.step" + i;
            String emitEvent = i < 7 ? "test.chain.step" + (i + 1) : null;
            store.addRule(buildRule(200L + i, "CHAIN_" + i, triggerEvent, emitEvent));
        }

        AutoExecutionEngine engine = createEngine(store);
        engine.dispatchDomainEvent(
                100000L,
                "test.chain.step1",
                "evt-chain-1",
                "{\"orderNo\":\"SO-2026-001\"}",
                AutoExecutionContext.root(),
                true,
                "tester");

        // 深度 0,1,2,3,4,5 共 6 条成功，第 7 条 depth=6 触发硬上限熔断
        assertEquals(7, store.runs.size());
        for (int i = 0; i < 6; i++) {
            assertEquals("SUCCESS", store.runs.get(i).getStatus());
            assertEquals(i, store.runs.get(i).getCascadeDepth());
        }
        SysAutoRun seventhRun = store.runs.get(6);
        assertEquals(6, seventhRun.getCascadeDepth());
        assertEquals("LOOP_BLOCKED", seventhRun.getStatus());
    }

    @Test
    void conditionEvaluatorTemplateInterpolatorAndSafeFieldProtectionWork() throws Exception {
        JsonNode payload = objectMapper.readTree(
                "{\"customerName\":\"远航集团\",\"amount\":550000,\"stage\":\"WON\",\"previous\":{\"stage\":\"NEGOTIATION\"},\"items\":[1,2,3]}");

        AutoConditionItemDTO c1 = new AutoConditionItemDTO();
        c1.setField("trigger.amount");
        c1.setOperator("GTE");
        c1.setValue("500000");

        AutoConditionItemDTO c2 = new AutoConditionItemDTO();
        c2.setField("stage");
        c2.setOperator("CHANGED_TO");
        c2.setFromValue("NEGOTIATION");
        c2.setValue("WON");

        assertTrue(AutoConditionEvaluator.matchesAll(List.of(c1, c2), "AND", payload));
        assertEquals(
                "商机赢单：远航集团（金额550000）",
                AutoTemplateInterpolator.render("商机赢单：{{trigger.customerName}}（金额{{amount}}）", payload));

        // 校验禁止无代码直接篡改敏感财务字段
        InMemoryAutomationStore store = new InMemoryAutomationStore();
        AutoFlowStepDTO forbiddenStep = new AutoFlowStepDTO();
        forbiddenStep.setNodeId("step-bad");
        forbiddenStep.setNodeName("篡改工资状态");
        forbiddenStep.setNodeType("UPDATE_ENTITY_FIELD");
        forbiddenStep.setEntityField("payroll_status");
        forbiddenStep.setEntityValue("PAID");

        SysAutoRule rule = new SysAutoRule();
        rule.setRuleId(301L);
        rule.setTenantId(100000L);
        rule.setRuleCode("BAD_FIELD_RULE");
        rule.setRuleName("非法字段规则");
        rule.setTriggerType("DOMAIN_EVENT");
        rule.setTriggerEventType("hr.payroll.sealed");
        rule.setFlowDslJson(objectMapper.writeValueAsString(List.of(forbiddenStep)));
        rule.setStatus("ACTIVE");
        store.addRule(rule);

        AutoExecutionEngine engine = createEngine(store);
        SysAutoRun failedRun = engine.executeRule(
                rule, "evt-bad-1", "{\"batchId\":1}", AutoExecutionContext.root(), 0, true, "tester");
        assertEquals("FAILED", failedRun.getStatus());
        assertNotNull(failedRun.getErrorMessage());
        assertTrue(failedRun.getErrorMessage().contains("payroll_status"));
    }

    private SysAutoRule buildRule(Long ruleId, String ruleCode, String triggerEvent, String emitEvent) throws Exception {
        AutoFlowStepDTO step = new AutoFlowStepDTO();
        step.setNodeId("node-" + ruleId);
        step.setNodeName("联动执行-" + ruleCode);
        step.setNodeType("CREATE_OA_PROJECT_OR_TASK");
        step.setTargetModule("OA");
        step.setTargetAction("CREATE_PROJECT");
        step.setTitleTemplate("自动项目-{{customerName}}");
        step.setEmittedEventType(emitEvent);

        SysAutoRule rule = new SysAutoRule();
        rule.setRuleId(ruleId);
        rule.setTenantId(100000L);
        rule.setRuleCode(ruleCode);
        rule.setRuleName("规则-" + ruleCode);
        rule.setTriggerType("DOMAIN_EVENT");
        rule.setTriggerEventType(triggerEvent);
        rule.setFlowDslJson(objectMapper.writeValueAsString(List.of(step)));
        rule.setMaxRunsPerMinute(300);
        rule.setStatus("ACTIVE");
        return rule;
    }

    private AutoExecutionEngine createEngine(InMemoryAutomationStore store) {
        SafeOutboundUrlValidator validator = new SafeOutboundUrlValidator(
                false, false, host -> new InetAddress[]{InetAddress.getByName("93.184.216.34")});
        return new AutoExecutionEngine(
                store.ruleMapperProxy(),
                store.runMapperProxy(),
                store.stepMapperProxy(),
                validator,
                null,
                objectMapper);
    }

    private static final class InMemoryAutomationStore {
        private final AtomicLong runIdSeq = new AtomicLong(1000L);
        private final AtomicLong stepIdSeq = new AtomicLong(5000L);
        private final List<SysAutoRule> rules = new ArrayList<>();
        private final List<SysAutoRun> runs = new ArrayList<>();
        private final Map<Long, List<SysAutoRunStep>> stepsByRun = new LinkedHashMap<>();

        private void addRule(SysAutoRule rule) {
            rules.add(rule);
        }

        private SysAutoRuleMapper ruleMapperProxy() {
            return (SysAutoRuleMapper) Proxy.newProxyInstance(
                    SysAutoRuleMapper.class.getClassLoader(),
                    new Class<?>[]{SysAutoRuleMapper.class},
                    (proxy, method, args) -> {
                        String name = method.getName();
                        if ("selectActiveByDomainEvent".equals(name)) {
                            Long tenantId = (Long) args[0];
                            String eventType = (String) args[1];
                            List<SysAutoRule> matched = new ArrayList<>();
                            for (SysAutoRule r : rules) {
                                if (tenantId.equals(r.getTenantId())
                                        && "ACTIVE".equals(r.getStatus())
                                        && eventType.equals(r.getTriggerEventType())) {
                                    matched.add(r);
                                }
                            }
                            return matched;
                        }
                        if ("incrementRunStats".equals(name)) {
                            return 1;
                        }
                        return null;
                    });
        }

        private SysAutoRunMapper runMapperProxy() {
            return (SysAutoRunMapper) Proxy.newProxyInstance(
                    SysAutoRunMapper.class.getClassLoader(),
                    new Class<?>[]{SysAutoRunMapper.class},
                    (proxy, method, args) -> {
                        String name = method.getName();
                        if ("insertRun".equals(name)) {
                            SysAutoRun run = (SysAutoRun) args[0];
                            run.setRunId(runIdSeq.incrementAndGet());
                            runs.add(run);
                            return 1;
                        }
                        if ("updateRunResult".equals(name)) {
                            return 1;
                        }
                        if ("countRuleRunsSince".equals(name)) {
                            return 0L;
                        }
                        return null;
                    });
        }

        private SysAutoRunStepMapper stepMapperProxy() {
            return (SysAutoRunStepMapper) Proxy.newProxyInstance(
                    SysAutoRunStepMapper.class.getClassLoader(),
                    new Class<?>[]{SysAutoRunStepMapper.class},
                    (proxy, method, args) -> {
                        String name = method.getName();
                        if ("insertStep".equals(name)) {
                            SysAutoRunStep step = (SysAutoRunStep) args[0];
                            step.setStepRunId(stepIdSeq.incrementAndGet());
                            stepsByRun.computeIfAbsent(step.getRunId(), k -> new ArrayList<>()).add(step);
                            return 1;
                        }
                        if ("selectByRunId".equals(name)) {
                            Long runId = (Long) args[1];
                            return stepsByRun.getOrDefault(runId, Collections.emptyList());
                        }
                        return null;
                    });
        }
    }
}
