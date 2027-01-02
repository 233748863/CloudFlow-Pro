package com.cloudflow.auth.automation;

import com.cloudflow.auth.automation.bridge.DomainEventAliasResolver;
import com.cloudflow.auth.automation.engine.AutoExecutionEngine;
import com.cloudflow.auth.automation.entity.SysAutoRule;
import com.cloudflow.auth.automation.entity.SysAutoRun;
import com.cloudflow.auth.automation.entity.SysAutoRunStep;
import com.cloudflow.auth.automation.mapper.SysAutoRuleMapper;
import com.cloudflow.auth.automation.mapper.SysAutoRunMapper;
import com.cloudflow.auth.automation.mapper.SysAutoRunStepMapper;
import com.cloudflow.auth.automation.service.AutomationRuleService;
import com.cloudflow.auth.report.semantic.ast.CompiledMetricExpr;
import com.cloudflow.auth.report.semantic.ast.SafeMetricAstParser;
import com.cloudflow.auth.report.semantic.entity.SysReportDrillHierarchy;
import com.cloudflow.auth.report.semantic.entity.SysReportMetric;
import com.cloudflow.auth.report.semantic.entity.SysReportSemanticField;
import com.cloudflow.auth.report.semantic.mapper.SysReportDrillHierarchyMapper;
import com.cloudflow.auth.report.semantic.mapper.SysReportMetricMapper;
import com.cloudflow.auth.report.semantic.mapper.SysReportSemanticFieldMapper;
import com.cloudflow.auth.service.report.ReportSemanticRuntimeEnricher;
import com.cloudflow.auth.webhook.security.SafeOutboundUrlValidator;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.report.ReportDataset;
import com.cloudflow.common.core.report.ReportRegistry;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.core.report.ReportRow;
import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventDispatcher;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthPhase1StopBleedingTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void domainEventAliasResolverAndWildcardDispatcherBridgeLegacyAndCatalogEvents() throws Exception {
        assertEquals("oa.contract.created", DomainEventAliasResolver.resolveCanonical("CONTRACT_CREATED"));
        assertEquals("oa.expense.paid", DomainEventAliasResolver.resolveCanonical("EXPENSE_CLAIM_PAID"));
        assertEquals("crm.opportunity.won", DomainEventAliasResolver.resolveCanonical("CRM_OPPORTUNITY_WON"));
        assertEquals("oa.contract.signed", DomainEventAliasResolver.resolveCanonical("oa.contract.signed"));

        List<String> received = new ArrayList<>();
        BusinessEventConsumer wildcard = new BusinessEventConsumer() {
            @Override
            public String eventType() {
                return BusinessEventDispatcher.WILDCARD_EVENT_TYPE;
            }

            @Override
            public void consume(BusinessEventEnvelope envelope) {
                received.add("WILD:" + envelope.getEventType());
            }
        };
        BusinessEventConsumer exact = new BusinessEventConsumer() {
            @Override
            public String eventType() {
                return "CONTRACT_CREATED";
            }

            @Override
            public void consume(BusinessEventEnvelope envelope) {
                received.add("EXACT:" + envelope.getEventType());
            }
        };

        BusinessEventDispatcher dispatcher = new BusinessEventDispatcher(List.of(exact, wildcard));
        assertTrue(dispatcher.supports("ANY_UNKNOWN_EVENT"));
        BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                .eventId("evt-1")
                .eventType("CONTRACT_CREATED")
                .tenantId(100000L)
                .payload("{}")
                .build();
        assertTrue(dispatcher.dispatch(envelope));
        assertEquals(List.of("EXACT:CONTRACT_CREATED", "WILD:CONTRACT_CREATED"), received);
    }

    @Test
    void resumeWaitingRunsClaimsAtomicallyAndNeverLoopsTwice() {
        AtomicInteger waitingState = new AtomicInteger(1); // 1=WAITING, 0=RESUMED
        AtomicInteger insertedRuns = new AtomicInteger(0);
        AtomicLong runIdSeq = new AtomicLong(500L);

        SysAutoRun waitingRun = new SysAutoRun();
        waitingRun.setRunId(10L);
        waitingRun.setTenantId(100000L);
        waitingRun.setRuleId(1L);
        waitingRun.setTraceId("trace-delay-1");
        waitingRun.setCascadeDepth(0);
        waitingRun.setTriggerEventId("evt-delay-1");
        waitingRun.setTriggerPayloadJson("{\"amount\":100}");
        waitingRun.setStatus("WAITING");
        waitingRun.setResumeTime(LocalDateTime.now().minusMinutes(1));

        SysAutoRule rule = new SysAutoRule();
        rule.setRuleId(1L);
        rule.setTenantId(100000L);
        rule.setRuleCode("DELAY_RULE");
        rule.setRuleName("延时通知");
        rule.setTriggerType("DOMAIN_EVENT");
        rule.setTriggerEventType("oa.contract.created");
        rule.setStatus("ACTIVE");
        rule.setFlowDslJson("[{\"nodeId\":\"n1\",\"nodeName\":\"等待\",\"nodeType\":\"DELAY\",\"delayMinutes\":1},"
                + "{\"nodeId\":\"n2\",\"nodeName\":\"通知\",\"nodeType\":\"SEND_NOTIFICATION\",\"titleTemplate\":\"完成\",\"contentTemplate\":\"已恢复\"}]");

        SysAutoRunStep delayStep = new SysAutoRunStep();
        delayStep.setStepOrder(1);
        delayStep.setStatus("WAITING");

        SysAutoRuleMapper ruleMapper = (SysAutoRuleMapper) Proxy.newProxyInstance(
                SysAutoRuleMapper.class.getClassLoader(),
                new Class<?>[]{SysAutoRuleMapper.class},
                (proxy, method, args) -> {
                    if ("selectById".equals(method.getName())) {
                        return rule;
                    }
                    if ("incrementRunStats".equals(method.getName())) {
                        return 1;
                    }
                    return defaultReturn(method.getReturnType());
                });

        SysAutoRunMapper runMapper = (SysAutoRunMapper) Proxy.newProxyInstance(
                SysAutoRunMapper.class.getClassLoader(),
                new Class<?>[]{SysAutoRunMapper.class},
                (proxy, method, args) -> {
                    if ("selectWaitingToResume".equals(method.getName())) {
                        return waitingState.get() == 1 ? List.of(waitingRun) : List.of();
                    }
                    if ("claimWaitingRun".equals(method.getName())) {
                        return waitingState.compareAndSet(1, 0) ? 1 : 0;
                    }
                    if ("insertRun".equals(method.getName())) {
                        SysAutoRun newRun = (SysAutoRun) args[0];
                        newRun.setRunId(runIdSeq.incrementAndGet());
                        insertedRuns.incrementAndGet();
                        return 1;
                    }
                    if ("updateRunResult".equals(method.getName())) {
                        return 1;
                    }
                    return defaultReturn(method.getReturnType());
                });

        SysAutoRunStepMapper stepMapper = (SysAutoRunStepMapper) Proxy.newProxyInstance(
                SysAutoRunStepMapper.class.getClassLoader(),
                new Class<?>[]{SysAutoRunStepMapper.class},
                (proxy, method, args) -> {
                    if ("selectByRunId".equals(method.getName())) {
                        return List.of(delayStep);
                    }
                    if ("insertStep".equals(method.getName())) {
                        return 1;
                    }
                    return defaultReturn(method.getReturnType());
                });

        SafeOutboundUrlValidator urlValidator = new SafeOutboundUrlValidator(
                false, true, host -> new InetAddress[]{InetAddress.getByName("93.184.216.34")});
        AutoExecutionEngine engine = new AutoExecutionEngine(ruleMapper, runMapper, stepMapper, urlValidator, null, objectMapper);
        AutomationRuleService service = new AutomationRuleService(null, ruleMapper, runMapper, stepMapper, engine, urlValidator, null, objectMapper);

        service.resumeWaitingRuns();
        service.resumeWaitingRuns();
        service.resumeWaitingRuns();

        assertEquals(1, insertedRuns.get());
        assertEquals(0, waitingState.get());
    }

    @Test
    void semanticRuntimeEnricherComputesSafeDivMetricsAndAttachesDrillHierarchies() throws Exception {
        UserContext.setTenantId(100000L);
        ReportDataset dataset = ReportRegistry.require("OA_EXPENSE");
        SafeMetricAstParser parser = new SafeMetricAstParser(objectMapper);
        CompiledMetricExpr compiled = parser.parseAndCompileFormula(
                "SAFE_DIV(SUM(PAID_AMOUNT), SUM(CLAIM_AMOUNT))",
                Set.of("PAID_AMOUNT", "CLAIM_AMOUNT"));

        SysReportSemanticField renamedField = new SysReportSemanticField();
        renamedField.setColumnCode("CLAIM_AMOUNT");
        renamedField.setDisplayName("报销申请总额(语义)");

        SysReportMetric metric = new SysReportMetric();
        metric.setMetricCode("PAYOUT_RATE");
        metric.setMetricName("报销兑付率");
        metric.setExprAstJson(compiled.canonicalAstJson());
        metric.setExprDisplay(compiled.displayExpression());
        metric.setFormatPattern("PERCENT_2");
        metric.setStatus("ACTIVE");

        SysReportDrillHierarchy hierarchy = new SysReportDrillHierarchy();
        hierarchy.setHierarchyId(9L);
        hierarchy.setHierarchyName("部门到费用类别");
        hierarchy.setLevelColumnsJson("[\"DEPT_ID\",\"CATEGORY\"]");
        hierarchy.setStatus("ACTIVE");

        SysReportSemanticFieldMapper fieldMapper = (SysReportSemanticFieldMapper) Proxy.newProxyInstance(
                SysReportSemanticFieldMapper.class.getClassLoader(),
                new Class<?>[]{SysReportSemanticFieldMapper.class},
                (proxy, method, args) -> "selectByDatasetCode".equals(method.getName()) ? List.of(renamedField) : defaultReturn(method.getReturnType()));
        SysReportMetricMapper metricMapper = (SysReportMetricMapper) Proxy.newProxyInstance(
                SysReportMetricMapper.class.getClassLoader(),
                new Class<?>[]{SysReportMetricMapper.class},
                (proxy, method, args) -> "selectByDatasetCode".equals(method.getName()) ? List.of(metric) : defaultReturn(method.getReturnType()));
        SysReportDrillHierarchyMapper hierarchyMapper = (SysReportDrillHierarchyMapper) Proxy.newProxyInstance(
                SysReportDrillHierarchyMapper.class.getClassLoader(),
                new Class<?>[]{SysReportDrillHierarchyMapper.class},
                (proxy, method, args) -> "selectByDatasetCode".equals(method.getName()) ? List.of(hierarchy) : defaultReturn(method.getReturnType()));

        ReportRow row1 = new ReportRow();
        row1.setDimension1("10");
        row1.setMeasure1(new BigDecimal("1000.00"));
        row1.setMeasure2(new BigDecimal("750.00"));
        ReportRow row2 = new ReportRow();
        row2.setDimension1("20");
        row2.setMeasure1(new BigDecimal("1000.00"));
        row2.setMeasure2(new BigDecimal("250.00"));

        ReportResult raw = new ReportResult(
                "OA_EXPENSE",
                List.of(
                        new ReportResult.Column("dimension1", "DEPT_ID", "部门", null, null),
                        new ReportResult.Column("measure1", "CLAIM_AMOUNT", "申报金额", "SUM", "元"),
                        new ReportResult.Column("measure2", "PAID_AMOUNT", "实付金额", "SUM", "元")),
                List.of(row1, row2),
                false,
                500,
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 1, 31),
                "报销统计",
                null);

        ReportSemanticRuntimeEnricher enricher = new ReportSemanticRuntimeEnricher(
                fieldMapper, metricMapper, hierarchyMapper, parser, objectMapper);
        ReportResult enriched = enricher.enrich(dataset, raw);

        assertEquals("报销申请总额(语义)", enriched.columns().get(1).title());
        assertEquals(1, enriched.computedMetrics().size());
        assertEquals("PAYOUT_RATE", enriched.computedMetrics().get(0).metricCode());
        assertEquals("0.5", enriched.computedMetrics().get(0).value());
        assertEquals(1, enriched.drillHierarchies().size());
        assertEquals(List.of("DEPT_ID", "CATEGORY"), enriched.drillHierarchies().get(0).levelColumns());
    }

    private static Object defaultReturn(Class<?> returnType) {
        if (returnType == boolean.class) {
            return false;
        }
        if (returnType == int.class) {
            return 0;
        }
        if (returnType == long.class) {
            return 0L;
        }
        return null;
    }
}
