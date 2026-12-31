package com.cloudflow.workflow.engine.sandbox;

import com.cloudflow.workflow.config.WorkflowProperties;
import com.cloudflow.workflow.exception.WorkflowException;
import groovy.lang.Binding;
import groovy.lang.GroovyShell;
import groovy.transform.TimedInterrupt;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.codehaus.groovy.ast.expr.ClosureExpression;
import org.codehaus.groovy.ast.expr.MethodPointerExpression;
import org.codehaus.groovy.ast.expr.MethodReferenceExpression;
import org.codehaus.groovy.ast.stmt.ForStatement;
import org.codehaus.groovy.ast.stmt.WhileStatement;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.customizers.ASTTransformationCustomizer;
import org.codehaus.groovy.control.customizers.SecureASTCustomizer;
import org.springframework.stereotype.Component;

/**
 * 严格白名单 Groovy 脚本沙箱（AST 静态白名单 + 关键危险字词预检 + 2 秒超时熔断）。
 */
@Component
@RequiredArgsConstructor
public class GroovyWhitelistSandbox {

    private static final Pattern FORBIDDEN_TOKENS = Pattern.compile(
            "\\b(Runtime|ProcessBuilder|System|Class|ClassLoader|Thread|File|Files|Paths|Socket|URL|URI|ScriptEngine|Eval|GroovyShell|MethodHandles|Unsafe|exec|exit|halt|getClass|classLoader|forName|invoke|newInstance|metaClass)\\b");

    private static final List<String> ALLOWED_RECEIVERS = List.of(
            Object.class.getName(),
            String.class.getName(),
            CharSequence.class.getName(),
            Number.class.getName(),
            Integer.class.getName(),
            Long.class.getName(),
            Double.class.getName(),
            Boolean.class.getName(),
            BigDecimal.class.getName(),
            Math.class.getName(),
            LocalDate.class.getName(),
            LocalDateTime.class.getName(),
            LocalTime.class.getName(),
            Collection.class.getName(),
            List.class.getName(),
            ArrayList.class.getName(),
            Set.class.getName(),
            Map.class.getName(),
            LinkedHashMap.class.getName()
    );

    private final WorkflowProperties properties;
    private final ExecutorService sandboxPool = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "wf-script-sandbox");
        thread.setDaemon(true);
        return thread;
    });

    public Object execute(String scriptBody, Map<String, Object> variables) {
        if (!properties.scriptEnabled()) {
            throw WorkflowException.scriptRejected("当前环境已禁用脚本节点执行");
        }
        validateScriptSyntaxSafety(scriptBody);
        long timeoutMs = Math.min(2000L, Math.max(200L, properties.scriptTimeoutMs()));
        CompilerConfiguration config = buildWhitelistConfig(timeoutMs);

        Map<String, Object> safeCopy = new LinkedHashMap<>();
        if (variables != null) {
            safeCopy.putAll(variables);
        }
        Binding binding = new Binding();
        binding.setVariable("form", Collections.unmodifiableMap(safeCopy));
        binding.setVariable("vars", Collections.unmodifiableMap(safeCopy));

        Callable<Object> task = () -> {
            GroovyShell shell = new GroovyShell(GroovyWhitelistSandbox.class.getClassLoader(), binding, config);
            return shell.evaluate(scriptBody);
        };
        Future<Object> future = sandboxPool.submit(task);
        try {
            return future.get(timeoutMs + 200L, TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.TimeoutException ex) {
            future.cancel(true);
            throw WorkflowException.scriptRejected("脚本执行超过安全时限(" + timeoutMs + "ms)，已强制中断");
        } catch (Exception ex) {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            throw WorkflowException.scriptRejected("脚本被安全沙箱拒绝或执行异常: " + cause.getMessage());
        }
    }

    public void validateScriptSyntaxSafety(String scriptBody) {
        if (scriptBody == null || scriptBody.isBlank()) {
            throw WorkflowException.scriptRejected("脚本内容不能为空");
        }
        if (scriptBody.length() > 8000) {
            throw WorkflowException.scriptRejected("脚本长度超过安全上限(8000字符)");
        }
        if (FORBIDDEN_TOKENS.matcher(scriptBody).find()) {
            throw WorkflowException.scriptRejected("脚本包含禁止调用的系统/反射/IO关键字，已被安全沙箱拦截");
        }
    }

    private CompilerConfiguration buildWhitelistConfig(long timeoutMs) {
        SecureASTCustomizer secure = new SecureASTCustomizer();
        secure.setClosuresAllowed(false);
        secure.setMethodDefinitionAllowed(false);
        secure.setPackageAllowed(false);
        secure.setIndirectImportCheckEnabled(true);
        secure.setImportsWhitelist(List.of(
                Math.class.getName(),
                BigDecimal.class.getName(),
                LocalDate.class.getName(),
                LocalDateTime.class.getName(),
                LocalTime.class.getName()
        ));
        secure.setStarImportsWhitelist(Collections.emptyList());
        secure.setStaticImportsWhitelist(Collections.emptyList());
        secure.setStaticStarImportsWhitelist(Collections.emptyList());
        secure.setReceiversWhiteList(ALLOWED_RECEIVERS);
        secure.setExpressionsBlacklist(List.of(
                ClosureExpression.class,
                MethodPointerExpression.class,
                MethodReferenceExpression.class
        ));
        secure.setStatementsBlacklist(List.of(
                ForStatement.class,
                WhileStatement.class
        ));

        CompilerConfiguration configuration = new CompilerConfiguration();
        configuration.addCompilationCustomizers(
                secure,
                new ASTTransformationCustomizer(
                        Map.of("value", timeoutMs, "unit", TimeUnit.MILLISECONDS,
                                "thrown", java.util.concurrent.TimeoutException.class),
                        TimedInterrupt.class
                )
        );
        return configuration;
    }
}
