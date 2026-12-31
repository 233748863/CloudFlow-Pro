package com.cloudflow.workflow.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cloudflow.workflow.config.WorkflowProperties;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.CrossFieldValidation;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.ConditionGroup;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.ConditionRule;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.VerificationConfig;
import com.cloudflow.workflow.domain.enums.DedupMode;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.domain.enums.MaskRule;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.ValidationResultVO;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.engine.core.InstanceStateMachine;
import com.cloudflow.workflow.engine.core.TopologyValidator;
import com.cloudflow.workflow.engine.expression.SafeExpressionEvaluator;
import com.cloudflow.workflow.engine.participant.DedupPolicy;
import com.cloudflow.workflow.engine.rewind.RewindPlanner;
import com.cloudflow.workflow.engine.sandbox.GroovyWhitelistSandbox;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.cloudflow.workflow.service.monitor.MetricAggregationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * 工作流 v2 核心引擎与低代码表单关键语义单元测试。
 */
class WorkflowCoreEngineTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final GraphCompiler graphCompiler = new GraphCompiler(objectMapper);
    private final GroovyWhitelistSandbox groovySandbox = new GroovyWhitelistSandbox(new WorkflowProperties());
    private final TopologyValidator topologyValidator = new TopologyValidator(graphCompiler, groovySandbox);
    private final SafeExpressionEvaluator evaluator = new SafeExpressionEvaluator();
    private final DedupPolicy dedupPolicy = new DedupPolicy();
    private final RewindPlanner rewindPlanner = new RewindPlanner();
    private final InstanceStateMachine stateMachine = new InstanceStateMachine();
    private final FormSchemaValidator formValidator = new FormSchemaValidator(evaluator, objectMapper);

    @Test
    void stateMachineShouldEnforceTenStateTransitionsAndTerminalCallbacks() {
        assertTrue(stateMachine.canTransition(InstanceStatus.RUNNING, InstanceStatus.PASSED));
        assertTrue(stateMachine.canTransition(InstanceStatus.RUNNING, InstanceStatus.WITHDRAWN));
        assertTrue(stateMachine.canTransition(InstanceStatus.RUNNING, InstanceStatus.TERMINATED));
        assertTrue(stateMachine.canTransition(InstanceStatus.RUNNING, InstanceStatus.INVALIDATED));
        assertTrue(stateMachine.canTransition(InstanceStatus.PAUSED, InstanceStatus.RUNNING));
        assertFalse(stateMachine.canTransition(InstanceStatus.PASSED, InstanceStatus.RUNNING));
        assertFalse(stateMachine.canTransition(InstanceStatus.WITHDRAWN, InstanceStatus.PASSED));
        assertEquals("WITHDRAWN", InstanceStatus.WITHDRAWN.toCallbackResult());
        assertEquals("AUTO_APPROVED", InstanceStatus.AUTO_PASSED.toCallbackResult());
    }

    @Test
    void topologyValidatorShouldDetectCyclesAndMultiIncomingProOnly() {
        WorkflowGraphDsl valid = linearGraph();
        ValidationResultVO validRes = topologyValidator.validate(valid);
        assertTrue(validRes.isValid());
        assertTrue(validRes.isSimpleModeCompatible());

        WorkflowGraphDsl cyclic = linearGraph();
        EdgeDef backEdge = new EdgeDef();
        backEdge.setId("edge_cycle");
        backEdge.setSource("node_app_1");
        backEdge.setTarget("node_app_1");
        cyclic.setEdges(List.of(cyclic.getEdges().get(0), cyclic.getEdges().get(1), backEdge));
        ValidationResultVO cycleRes = topologyValidator.validate(cyclic);
        assertFalse(cycleRes.isValid());
        assertTrue(cycleRes.getErrors().stream().anyMatch(e -> "CYCLE_DEADLOCK".equals(e.getCode())));
    }

    @Test
    void groovySandboxShouldAllowSafeMathAndBlockDangerousCalls() {
        WorkflowProperties props = new WorkflowProperties();
        GroovyWhitelistSandbox sandbox = new GroovyWhitelistSandbox(props);

        Object result = sandbox.execute("form.amount * 2 + 100", Map.of("amount", 500));
        assertEquals(1100, ((Number) result).intValue());

        assertThrows(WorkflowException.class,
                () -> sandbox.execute("Runtime.getRuntime().exec('whoami')", Map.of()));
        assertThrows(WorkflowException.class,
                () -> sandbox.execute("new java.io.File('/etc/passwd').text", Map.of()));
        assertThrows(WorkflowException.class,
                () -> sandbox.execute("System.exit(0)", Map.of()));
    }

    @Test
    void dedupPolicyShouldProtectHandlingAndSignatureNodes() {
        NodeDef approval = new NodeDef();
        approval.setId("n1");
        approval.setType("APPROVAL");
        assertTrue(dedupPolicy.shouldAutoSkip(DedupMode.KEEP_FIRST, approval, List.of(101L), null, Set.of(101L), Set.of()));
        assertTrue(dedupPolicy.shouldAutoSkip(DedupMode.ADJACENT, approval, List.of(101L), 101L, Set.of(), Set.of()));
        assertTrue(dedupPolicy.shouldAutoSkip(DedupMode.KEEP_LAST, approval, List.of(101L), null, Set.of(), Set.of(101L)));

        // 高敏手写签字节点受保护禁止跳过
        VerificationConfig verify = new VerificationConfig();
        verify.setRequireSignature(Boolean.TRUE);
        approval.getConfig().setVerification(verify);
        assertFalse(dedupPolicy.shouldAutoSkip(DedupMode.KEEP_FIRST, approval, List.of(101L), 101L, Set.of(101L), Set.of(101L)));

        // 经办办理节点受保护禁止跳过
        NodeDef handling = new NodeDef();
        handling.setId("h1");
        handling.setType("HANDLING");
        assertFalse(dedupPolicy.shouldAutoSkip(DedupMode.KEEP_FIRST, handling, List.of(101L), 101L, Set.of(101L), Set.of(101L)));
    }

    @Test
    void rewindPlannerShouldDetectRoutingFieldChanges() {
        WorkflowGraphDsl dsl = linearGraph();
        ConditionRule rule = new ConditionRule();
        rule.setField("form.amount");
        rule.setOperator("GTE");
        rule.setValue(10000);
        ConditionGroup group = new ConditionGroup();
        group.setLogic("AND");
        group.setRules(List.of(rule));
        dsl.getEdges().get(0).setConditionGroup(group);

        CompiledGraph compiled = graphCompiler.compile(dsl);
        assertTrue(rewindPlanner.hasRoutingFieldChanged(compiled, Map.of("amount", 3000), Map.of("amount", 20000)));
        assertFalse(rewindPlanner.hasRoutingFieldChanged(compiled, Map.of("amount", 3000), Map.of("amount", 3000, "remark", "updated")));
    }

    @Test
    void formSchemaValidatorShouldEnforceCrossFieldBudgetCapAndContainerFlattening() {
        FormSchemaDsl schema = new FormSchemaDsl();
        FormItemDef section = new FormItemDef();
        section.setId("sec_1");
        section.setType("section");
        section.setLabel("基础信息");

        FormItemDef total = new FormItemDef();
        total.setId("totalAmount");
        total.setType("money");
        total.setLabel("报销总额");
        total.setRequired(Boolean.TRUE);
        total.setMin(BigDecimal.ZERO);
        section.setChildren(List.of(total));
        schema.setItems(List.of(section));

        CrossFieldValidation cap = new CrossFieldValidation();
        cap.setId("val_cap");
        cap.setExpr("form.tripBudget == null || form.totalAmount <= form.tripBudget");
        cap.setMessage("报销总额不得超过出差核定预算");
        schema.setCrossFieldValidations(List.of(cap));

        formValidator.validateSubmission(schema, Map.of("totalAmount", 800, "tripBudget", 1000), Map.of(), true);
        assertThrows(WorkflowException.class,
                () -> formValidator.validateSubmission(schema, Map.of("totalAmount", 1500, "tripBudget", 1000), Map.of(), true));
    }

    @Test
    void realPercentileAndMaskRulesShouldBeExact() {
        List<Long> samples = List.of(100L, 200L, 300L, 400L, 500L, 600L, 700L, 800L, 900L, 10000L);
        assertEquals(500L, MetricAggregationService.percentile(samples, 50.0));
        assertEquals(10000L, MetricAggregationService.percentile(samples, 95.0));

        assertEquals("138****8888", MaskRule.PHONE.apply("13812348888"));
        assertEquals("¥***.**", MaskRule.AMOUNT.apply("12800.00"));
        assertEquals("报销单-5000", evaluator.renderTemplate("{{process.title}}-{{form.amount}}",
                Map.of("process", Map.of("title", "报销单"), "form", Map.of("amount", 5000))));
    }

    private WorkflowGraphDsl linearGraph() {
        WorkflowGraphDsl dsl = new WorkflowGraphDsl();
        NodeDef start = new NodeDef();
        start.setId("node_start");
        start.setType("START");
        start.setTitle("开始");
        NodeDef app = new NodeDef();
        app.setId("node_app_1");
        app.setType("APPROVAL");
        app.setTitle("部门审批");
        app.getConfig().setApproverSource("DEPT_MANAGER");
        NodeDef end = new NodeDef();
        end.setId("node_end");
        end.setType("END");
        end.setTitle("结束");

        EdgeDef e1 = new EdgeDef();
        e1.setId("e1");
        e1.setSource("node_start");
        e1.setTarget("node_app_1");
        EdgeDef e2 = new EdgeDef();
        e2.setId("e2");
        e2.setSource("node_app_1");
        e2.setTarget("node_end");

        dsl.setNodes(List.of(start, app, end));
        dsl.setEdges(List.of(e1, e2));
        return dsl;
    }
}
