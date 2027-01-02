package com.cloudflow.workflow;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.SubTableColumn;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.ConditionRule;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.VerificationConfig;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.TaskActionReq;
import com.cloudflow.workflow.domain.entity.WfCountersignGroup;
import com.cloudflow.workflow.domain.entity.WfCountersignVote;
import com.cloudflow.workflow.domain.enums.ApproverSource;
import com.cloudflow.workflow.engine.countersign.CountersignEngine;
import com.cloudflow.workflow.engine.expression.SafeExpressionEvaluator;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfCountersignGroupMapper;
import com.cloudflow.workflow.mapper.WfCountersignVoteMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.approval.SecondaryVerifyService;
import com.cloudflow.workflow.service.callback.HttpTriggerAsyncExecutor;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowPhase1StopBleedingTest {

    @Test
    void approverSourceAndExpressionAliasesMatchFrontendDesigner() {
        assertEquals(ApproverSource.USERS, ApproverSource.parseOrDefault("SPECIFIED_USERS", ApproverSource.DEPT_MANAGER));
        assertEquals(ApproverSource.VARIABLE_USER, ApproverSource.parseOrDefault("FORM_USER_FIELD", ApproverSource.DEPT_MANAGER));

        SafeExpressionEvaluator evaluator = new SafeExpressionEvaluator();
        ConditionRule neq = new ConditionRule();
        neq.setField("type");
        neq.setOperator("NEQ");
        neq.setValue("NORMAL");
        assertTrue(evaluator.evaluateRule(neq, Map.of("type", "URGENT")));

        ConditionRule notEmpty = new ConditionRule();
        notEmpty.setField("reason");
        notEmpty.setOperator("NOT_EMPTY");
        assertTrue(evaluator.evaluateRule(notEmpty, Map.of("reason", "设备采购")));
    }

    @Test
    void secondaryVerifyRejectsMissingOtpInRedis() {
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = (ValueOperations<String, String>) Proxy.newProxyInstance(
                ValueOperations.class.getClassLoader(),
                new Class<?>[]{ValueOperations.class},
                (proxy, method, args) -> null);

        StringRedisTemplate redis = new StringRedisTemplate() {
            @Override
            public ValueOperations<String, String> opsForValue() {
                return valueOps;
            }
        };

        SecondaryVerifyService verifyService = new SecondaryVerifyService(null, redis);
        VerificationConfig cfg = new VerificationConfig();
        cfg.setSecondaryAuth("SMS_OTP");
        TaskActionReq req = new TaskActionReq();
        req.setVerifyCode("123456");

        assertThrows(WorkflowException.class,
                () -> verifyService.verifyForHighSensitiveNode(100000L, 10L, cfg, req));
    }

    @Test
    void httpTriggerBlocksInternalAndLoopbackSsrfTargets() {
        HttpTriggerAsyncExecutor executor = new HttpTriggerAsyncExecutor(null, null, new ObjectMapper());
        assertThrows(SecurityException.class,
                () -> executor.sendHttp("POST", "http://127.0.0.1:9001/inner/test", null, Map.of(), "{}", 3000));
        assertThrows(SecurityException.class,
                () -> executor.sendHttp("POST", "http://169.254.169.254/latest/meta-data/", null, Map.of(), "{}", 3000));
        assertThrows(SecurityException.class,
                () -> executor.sendHttp("POST", "http://192.168.1.173:19001/actuator/health", null, Map.of(), "{}", 3000));
    }

    @Test
    void countersignRemoveVotersReevaluatesAllModeWithoutDeadlock() {
        WfCountersignGroup group = new WfCountersignGroup();
        group.setGroupId("csg_1");
        group.setTenantId(100000L);
        group.setSignMode("ALL");
        group.setTotalCount(2);
        group.setVotedCount(1);
        group.setApproveCount(1);
        group.setRejectCount(0);
        group.setTotalWeight(new BigDecimal("2"));
        group.setApproveWeight(new BigDecimal("1"));
        group.setRejectWeight(BigDecimal.ZERO);
        group.setPassWeight(new BigDecimal("2"));
        group.setStatus("VOTING");

        WfCountersignVote pendingVote = new WfCountersignVote();
        pendingVote.setGroupId("csg_1");
        pendingVote.setVoterId(202L);
        pendingVote.setVoteResult("PENDING");
        pendingVote.setVoteWeight(BigDecimal.ONE);

        WfCountersignGroupMapper groupMapper = (WfCountersignGroupMapper) Proxy.newProxyInstance(
                WfCountersignGroupMapper.class.getClassLoader(),
                new Class<?>[]{WfCountersignGroupMapper.class},
                (proxy, method, args) -> {
                    if ("selectByTenantAndId".equals(method.getName())) {
                        return group;
                    }
                    if ("updateById".equals(method.getName())) {
                        return 1;
                    }
                    return defaultReturnValue(method.getReturnType());
                });

        WfCountersignVoteMapper voteMapper = (WfCountersignVoteMapper) Proxy.newProxyInstance(
                WfCountersignVoteMapper.class.getClassLoader(),
                new Class<?>[]{WfCountersignVoteMapper.class},
                (proxy, method, args) -> {
                    if ("selectByGroupAndVoter".equals(method.getName())) {
                        return pendingVote;
                    }
                    if ("updateById".equals(method.getName())) {
                        return 1;
                    }
                    return defaultReturnValue(method.getReturnType());
                });

        WfTaskMapper taskMapper = (WfTaskMapper) Proxy.newProxyInstance(
                WfTaskMapper.class.getClassLoader(),
                new Class<?>[]{WfTaskMapper.class},
                (proxy, method, args) -> {
                    if ("selectTodoByCountersignGroup".equals(method.getName())) {
                        return List.of();
                    }
                    return defaultReturnValue(method.getReturnType());
                });

        CountersignEngine engine = new CountersignEngine(groupMapper, voteMapper, taskMapper, null, new ObjectMapper());
        CountersignEngine.VoteOutcome outcome = engine.removeVoters(100000L, "csg_1", List.of(202L));
        assertEquals("PASSED", outcome.groupStatus());
        assertEquals(1, group.getTotalCount());
        assertEquals("CANCELLED", pendingVote.getVoteResult());
    }

    @Test
    void formSchemaValidatorRecomputesTamperedFormulaTotalsOnServer() {
        FormSchemaDsl dsl = new FormSchemaDsl();
        FormItemDef table = new FormItemDef();
        table.setId("items");
        table.setType("sub-table");
        table.setLabel("报销明细");
        SubTableColumn qty = new SubTableColumn();
        qty.setId("qty");
        qty.setType("number");
        SubTableColumn price = new SubTableColumn();
        price.setId("price");
        price.setType("money");
        SubTableColumn subtotal = new SubTableColumn();
        subtotal.setId("subtotal");
        subtotal.setType("formula");
        subtotal.setFormulaExpr("qty * price");
        table.setColumns(List.of(qty, price, subtotal));

        FormItemDef total = new FormItemDef();
        total.setId("totalAmount");
        total.setType("formula");
        total.setLabel("报销总额");
        total.setFormulaExpr("SUM(items.subtotal)");
        dsl.setItems(List.of(table, total));

        Map<String, Object> row1 = new LinkedHashMap<>();
        row1.put("qty", 3);
        row1.put("price", 5000);
        row1.put("subtotal", 1);
        Map<String, Object> row2 = new LinkedHashMap<>();
        row2.put("qty", 2);
        row2.put("price", 4000);
        row2.put("subtotal", 1);
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(row1);
        rows.add(row2);

        Map<String, Object> formData = new LinkedHashMap<>();
        formData.put("items", rows);
        formData.put("totalAmount", 10);

        FormSchemaValidator validator = new FormSchemaValidator(new SafeExpressionEvaluator(), new ObjectMapper());
        validator.validateSubmission(dsl, formData, Map.of(), true);

        assertEquals(new BigDecimal("15000.00"), row1.get("subtotal"));
        assertEquals(new BigDecimal("8000.00"), row2.get("subtotal"));
        assertEquals(new BigDecimal("23000.00"), formData.get("totalAmount"));
    }

    private static Object defaultReturnValue(Class<?> returnType) {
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
