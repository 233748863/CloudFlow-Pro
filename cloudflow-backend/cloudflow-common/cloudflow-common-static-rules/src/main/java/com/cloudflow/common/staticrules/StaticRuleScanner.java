package com.cloudflow.common.staticrules;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 主代码静态规则扫描器。
 *
 * <p>包含原有全仓安全与 SQL 硬规则，以及重构架构三条新增红线：
 * <ul>
 *   <li>{@code FORBIDDEN_WEAK_TYPE_CONTROLLER}：禁止控制器返回或接收弱类型 DynamicMapVO / Map&lt;String, Object&gt; / R&lt;Object&gt; / JsonNode</li>
 *   <li>{@code CONTROLLER_EXPOSES_ENTITY}：禁止控制器方法签名直接暴露带 @TableName 注解的数据库实体</li>
 *   <li>{@code JAVA_COMPLEX_WRAPPER_SQL}：禁止在 Java 中链式拼接复杂 QueryWrapper / LambdaQueryWrapper 查询（条件调用 >= 4 次）</li>
 * </ul>
 * 对已完成净身的底座模块与阶段 0 样板控制器强制 ERROR 阻断，对尚未重构的存量业务模块输出分模块量化基线 WARN。</p>
 */
public class StaticRuleScanner {

    private static final Pattern METHOD_SIGNATURE = Pattern.compile(
            "^(public|protected|private)\\s+.*\\(.*\\)\\s*(\\{.*|throws\\s+.*)?$");
    private static final Pattern METHOD_SIGNATURE_START = Pattern.compile(
            "^(public|protected|private)\\s+(?!class\\b|interface\\b|enum\\b|record\\b).*\\(.*$");
    private static final Pattern MYBATIS_SQL_ANNOTATION = Pattern.compile(
            "^@(?:org\\.apache\\.ibatis\\.annotations\\.)?(?:Select|Update|Insert|Delete)(?:Provider)?\\s*\\(");
    private static final Pattern CLASS_NAME_PATTERN = Pattern.compile(
            "\\b(?:class|record)\\s+([A-Z][A-Za-z0-9_]*)\\b");
    private static final Pattern WEAK_CONTROLLER_TYPE = Pattern.compile(
            "\\bDynamicMapVO\\b|\\bR\\s*<\\s*(?:Object|\\?)\\s*>|\\bR\\s*<\\s*Map\\s*<|\\bMap\\s*<\\s*String\\s*,\\s*(?:Object|\\?)\\s*>|\\bJsonNode\\b|\\bObjectNode\\b");
    private static final Pattern WRAPPER_CREATION = Pattern.compile(
            "\\bnew\\s+(?:Lambda)?QueryWrapper\\b|\\bWrappers\\s*\\.\\s*(?:<[^>]+>\\s*)?(?:lambdaQuery|query)\\s*\\(");
    private static final Pattern WRAPPER_CHAIN_OP = Pattern.compile(
            "\\.(?:eq|ne|gt|ge|lt|le|like|likeLeft|likeRight|notLike|in|notIn|between|notBetween|isNull|isNotNull|and|or|orderByAsc|orderByDesc|groupBy|having)\\s*\\(");

    private static final int COMPLEX_WRAPPER_THRESHOLD = 4;
    private static final String CLASSPATH_WHITELIST = "static-rules/static-rules-whitelist.txt";
    private static final String AUDIT_IMMUTABLE_MARKER = "ERR.AUDIT_IMMUTABLE";
    private static final String[] WRITE_KEYWORDS = {
            "add", "create", "submit", "approve", "reject", "publish", "cancel", "convert",
            "receive", "handover", "save", "update", "delete", "remove", "terminate", "pause",
            "resume", "archive", "restore", "rollback", "replay", "ignore", "deploy", "draft",
            "record", "bind", "unbind", "void", "writeoff", "invalidate"
    };

    /** 已净身范围：三条新增架构红线在此范围内硬阻断 ERROR */
    private static final List<String> STRICT_ARCHITECTURE_MARKERS = List.of(
            "/cloudflow-common/",
            "/cloudflow-gateway/",
            "/cloudflow-auth/",
            "/cloudflow-service-workflow/",
            "/cloudflow-service-oa/",
            "/cloudflow-service-hr/",
            "/cloudflow-service-crm/",
            "/workplaceoverviewcontroller.java",
            "/crmcustomersv2controller.java",
            "/approvalworkspacecontroller.java"
    );

    private final Path root;
    private final boolean strictAll;
    private final Set<String> extraStrictModules;

    public StaticRuleScanner(Path root) {
        this.root = root;
        this.strictAll = Boolean.parseBoolean(System.getProperty("cloudflow.staticRules.strictAll", "false"));
        String configuredModules = System.getProperty("cloudflow.staticRules.strictModules", "");
        Set<String> modules = new LinkedHashSet<>();
        if (!configuredModules.isBlank()) {
            for (String item : configuredModules.split(",")) {
                String trimmed = item.trim().toLowerCase(Locale.ROOT);
                if (!trimmed.isEmpty()) {
                    modules.add(trimmed);
                }
            }
        }
        this.extraStrictModules = Collections.unmodifiableSet(modules);
    }

    public void scan() throws IOException {
        List<Path> javaFiles = collectMainJavaFiles();
        Set<String> entityClassNames = discoverTableNameEntities(javaFiles);
        Set<String> whitelist = loadWhitelist();

        List<String> hardFindings = new ArrayList<>();
        Map<String, Integer> baselineCountsByRule = new TreeMap<>();
        Map<String, Integer> baselineCountsByModule = new TreeMap<>();
        Map<String, Set<String>> baselineFilesByRule = new LinkedHashMap<>();

        for (Path file : javaFiles) {
            ScanOutcome outcome = scanFile(file, whitelist, entityClassNames);
            hardFindings.addAll(outcome.errors);
            for (BaselineWarning warning : outcome.warnings) {
                baselineCountsByRule.merge(warning.rule, 1, Integer::sum);
                baselineCountsByModule.merge(warning.module, 1, Integer::sum);
                baselineFilesByRule.computeIfAbsent(warning.rule, ignored -> new LinkedHashSet<>())
                        .add(warning.filePath);
            }
        }

        printBaselineSummary(baselineCountsByRule, baselineFilesByRule, baselineCountsByModule);

        if (hardFindings.isEmpty()) {
            System.out.println("[static-rules] hard check passed: 0 errors (whitelist entries: " + whitelist.size() + ")");
            return;
        }
        System.out.println("[static-rules] hard violations:");
        for (String finding : hardFindings) {
            System.out.println(finding);
        }
        throw new IllegalStateException("Static rule violations: " + hardFindings.size());
    }

    private List<Path> collectMainJavaFiles() throws IOException {
        List<Path> result = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (!isIgnored(file) && file.toString().endsWith(".java")) {
                    result.add(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return result;
    }

    private Set<String> discoverTableNameEntities(List<Path> javaFiles) throws IOException {
        Set<String> entities = new HashSet<>();
        for (Path file : javaFiles) {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            boolean hasTableName = false;
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.startsWith("@TableName")) {
                    hasTableName = true;
                }
                if (hasTableName && isClassDeclaration(trimmed)) {
                    Matcher matcher = CLASS_NAME_PATTERN.matcher(trimmed);
                    if (matcher.find()) {
                        entities.add(matcher.group(1));
                    }
                    break;
                }
            }
        }
        return entities;
    }

    private ScanOutcome scanFile(Path file, Set<String> whitelist, Set<String> entityClassNames) throws IOException {
        ScanOutcome outcome = new ScanOutcome();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        String normalizedPath = file.toString().replace('\\', '/');
        String lowerPath = normalizedPath.toLowerCase(Locale.ROOT);
        String moduleName = extractModuleName(normalizedPath);
        boolean strictArchitecture = isStrictArchitectureScope(lowerPath, moduleName);

        boolean authSensitiveController = lowerPath.endsWith("/authcontroller.java")
                || lowerPath.endsWith("/captchacontroller.java");
        boolean controllerSource = lowerPath.contains("/controller/")
                || lowerPath.endsWith("controller.java")
                || lowerPath.endsWith("controllers.java");
        boolean feignLike = lowerPath.contains("/remote/")
                || lowerPath.endsWith("/remoteauthcontroller.java")
                || lines.stream().anyMatch(line -> line.contains("@FeignClient"));
        boolean wrapperCheckedSource = controllerSource
                || lowerPath.contains("/service/")
                || lowerPath.endsWith("service.java")
                || lowerPath.endsWith("serviceimpl.java");

        boolean classTransactional = false;
        List<String> classAnnotations = new ArrayList<>();
        boolean inTransactionalMethod = false;
        int transactionalMethodDepth = 0;
        List<String> pendingAnnotations = new ArrayList<>();
        int openAnnotationParens = 0;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String trimmed = line.trim();
            if (isMybatisSqlAnnotation(trimmed) && !isWhitelisted(whitelist, file, i + 1)) {
                outcome.errors.add(format(file, i + 1, "MYBATIS_ANNOTATION_SQL", trimmed));
            }
            if (openAnnotationParens > 0) {
                int lastIdx = pendingAnnotations.size() - 1;
                pendingAnnotations.set(lastIdx, pendingAnnotations.get(lastIdx) + " " + trimmed);
                openAnnotationParens += parenDelta(trimmed);
                if (openAnnotationParens < 0) {
                    openAnnotationParens = 0;
                }
                continue;
            }
            if (trimmed.startsWith("@")) {
                pendingAnnotations.add(trimmed);
                openAnnotationParens = Math.max(0, parenDelta(trimmed));
                continue;
            }
            if (isClassDeclaration(trimmed)) {
                classAnnotations = new ArrayList<>(pendingAnnotations);
                if (hasAnnotation(pendingAnnotations, "@Transactional")) {
                    classTransactional = true;
                }
            }
            boolean methodSignature = isMethodSignature(trimmed);
            boolean multilineMethodStart = !methodSignature && isMultilineMethodStart(trimmed);
            if (methodSignature || multilineMethodStart) {
                String fullSignature = methodSignature ? trimmed : collectMultilineSignature(lines, i);
                List<String> effectiveAnnotations = new ArrayList<>(classAnnotations);
                effectiveAnnotations.addAll(pendingAnnotations);
                boolean hasMapping = pendingAnnotations.stream().anyMatch(this::isMappingAnnotation);
                boolean hasPermissionGuard = hasPermissionGuard(effectiveAnnotations);
                boolean hasPost = pendingAnnotations.stream().anyMatch(s -> s.contains("@PostMapping"));
                boolean hasRepeat = pendingAnnotations.stream().anyMatch(s -> s.contains("@RepeatSubmit"));
                boolean hasRepeatDisabled = pendingAnnotations.stream().anyMatch(s -> s.contains("@RepeatSubmit.Disabled"));
                boolean hasRate = pendingAnnotations.stream().anyMatch(s -> s.contains("@RateLimiter"));
                boolean writeSemantic = isWriteSemantic(fullSignature, pendingAnnotations);
                boolean publicReadEndpoint = isPublicReadEndpoint(lowerPath, fullSignature, hasPost, hasRate, hasRepeatDisabled);
                boolean hasHighRiskAction = hasAnnotation(pendingAnnotations, "@HighRiskAction");
                boolean hasAudit = hasAnnotation(effectiveAnnotations, "@Audit")
                        || hasAnnotation(effectiveAnnotations, "@Auditable");

                if (hasHighRiskAction && !hasAudit && !isWhitelisted(whitelist, file, i + 1)) {
                    outcome.errors.add(format(file, i + 1, "HIGH_RISK_AUDIT_REQUIRED", trimmed));
                }
                if (controllerSource && !feignLike && hasMapping && !hasPermissionGuard
                        && !publicReadEndpoint
                        && !isWhitelisted(whitelist, file, i + 1)) {
                    outcome.errors.add(format(file, i + 1, "PERMISSION_GUARD", trimmed));
                }
                if (controllerSource && !feignLike && !authSensitiveController && hasPost && writeSemantic
                        && !hasRepeat && !hasRepeatDisabled
                        && !isWhitelisted(whitelist, file, i + 1)) {
                    outcome.errors.add(format(file, i + 1, "POST_NO_REPEAT", trimmed));
                }
                if (controllerSource && !feignLike && authSensitiveController
                        && (hasPost || publicReadEndpoint)
                        && !hasRate
                        && !isWhitelisted(whitelist, file, i + 1)) {
                    outcome.errors.add(format(file, i + 1, "AUTH_NO_RATE", trimmed));
                }

                // 新增规则 1：禁止控制器弱类型 DynamicMapVO / Map<String, Object> / R<Object> / JsonNode
                if (controllerSource && !feignLike && hasMapping
                        && WEAK_CONTROLLER_TYPE.matcher(fullSignature).find()) {
                    recordArchitectureFinding(outcome, strictArchitecture, file, normalizedPath, moduleName,
                            i + 1, "FORBIDDEN_WEAK_TYPE_CONTROLLER", trimmed);
                }

                // 新增规则 2：禁止控制器直接暴露 @TableName 数据库实体
                if (controllerSource && !feignLike && hasMapping) {
                    String exposedEntity = findExposedEntity(fullSignature, entityClassNames);
                    if (exposedEntity != null) {
                        recordArchitectureFinding(outcome, strictArchitecture, file, normalizedPath, moduleName,
                                i + 1, "CONTROLLER_EXPOSES_ENTITY", exposedEntity + " in " + trimmed);
                    }
                }

                inTransactionalMethod = classTransactional || hasAnnotation(pendingAnnotations, "@Transactional");
                transactionalMethodDepth = inTransactionalMethod ? braceDelta(line) : 0;
            }
            if (!trimmed.isBlank() && !trimmed.startsWith("@") && !trimmed.startsWith("//") && !trimmed.startsWith("/*")
                    && !trimmed.startsWith("*") && !trimmed.startsWith("*/")) {
                pendingAnnotations.clear();
            }
            if (inTransactionalMethod && isWorkflowInvocationLine(line) && !lowerPath.contains("cloudflow-service-workflow")
                    && !isWhitelisted(whitelist, file, i + 1)) {
                outcome.errors.add(format(file, i + 1, "TXN_WORKFLOW", trimmed));
            }
            if ((line.contains("SELECT ") || line.contains("UPDATE ") || line.contains("DELETE ") || line.contains("INSERT "))
                    && line.contains("+") && !isWhitelisted(whitelist, file, i + 1)) {
                outcome.errors.add(format(file, i + 1, "SQL_CONCAT", trimmed));
            }
            if (line.contains(".last(") && !isWhitelisted(whitelist, file, i + 1)) {
                outcome.errors.add(format(file, i + 1, "MP_SQL_LAST", trimmed));
            }
            if (line.contains(".apply(\"") && !isWhitelisted(whitelist, file, i + 1)) {
                outcome.errors.add(format(file, i + 1, "MP_SQL_APPLY", trimmed));
            }
            if (isImmutableLogDeletion(file, line) && !isWhitelisted(whitelist, file, i + 1)) {
                outcome.errors.add(format(file, i + 1, "AUDIT_LOG_DELETE_CALL", trimmed));
            }

            // 新增规则 3：禁止在 Java Service/Controller 中链式组装复杂 QueryWrapper / LambdaQueryWrapper
            if (wrapperCheckedSource && WRAPPER_CREATION.matcher(line).find()) {
                int chainCount = countWrapperChainOps(lines, i);
                if (chainCount >= COMPLEX_WRAPPER_THRESHOLD) {
                    recordArchitectureFinding(outcome, strictArchitecture, file, normalizedPath, moduleName,
                            i + 1, "JAVA_COMPLEX_WRAPPER_SQL",
                            "wrapper chain ops=" + chainCount + " -> " + trimmed);
                }
            }

            if (inTransactionalMethod && !methodSignature) {
                transactionalMethodDepth += braceDelta(line);
                if (transactionalMethodDepth <= 0) {
                    inTransactionalMethod = false;
                }
            }
        }
        return outcome;
    }

    private void recordArchitectureFinding(ScanOutcome outcome,
                                           boolean strictArchitecture,
                                           Path file,
                                           String normalizedPath,
                                           String moduleName,
                                           int lineNumber,
                                           String rule,
                                           String snippet) {
        if (strictArchitecture) {
            outcome.errors.add(format(file, lineNumber, rule, snippet));
        } else {
            outcome.warnings.add(new BaselineWarning(rule, moduleName, normalizedPath));
        }
    }

    private void printBaselineSummary(Map<String, Integer> countsByRule,
                                      Map<String, Set<String>> filesByRule,
                                      Map<String, Integer> countsByModule) {
        if (countsByRule.isEmpty()) {
            return;
        }
        System.out.println("[static-rules] legacy Stage 2-6 architecture baseline (WARN, non-blocking until module refactor):");
        for (Map.Entry<String, Integer> entry : countsByRule.entrySet()) {
            int fileCount = filesByRule.getOrDefault(entry.getKey(), Collections.emptySet()).size();
            System.out.println("  - " + entry.getKey() + ": " + entry.getValue() + " hits across " + fileCount + " files");
        }
        System.out.println("  - by module: " + countsByModule);
    }

    private boolean isStrictArchitectureScope(String lowerPath, String moduleName) {
        if (strictAll) {
            return true;
        }
        if (extraStrictModules.contains(moduleName.toLowerCase(Locale.ROOT))) {
            return true;
        }
        for (String marker : STRICT_ARCHITECTURE_MARKERS) {
            if (lowerPath.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private String extractModuleName(String normalizedPath) {
        String rootPrefix = root.toString().replace('\\', '/');
        String relative = normalizedPath.startsWith(rootPrefix)
                ? normalizedPath.substring(rootPrefix.length())
                : normalizedPath;
        if (relative.startsWith("/")) {
            relative = relative.substring(1);
        }
        int slash = relative.indexOf('/');
        return slash > 0 ? relative.substring(0, slash) : relative;
    }

    private String collectMultilineSignature(List<String> lines, int startIndex) {
        StringBuilder builder = new StringBuilder();
        int limit = Math.min(lines.size(), startIndex + 10);
        for (int idx = startIndex; idx < limit; idx++) {
            String part = lines.get(idx).trim();
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(part);
            if (part.contains("{") || part.endsWith(";")) {
                break;
            }
        }
        return builder.toString();
    }

    private String findExposedEntity(String signature, Set<String> entityClassNames) {
        if (entityClassNames.isEmpty()) {
            return null;
        }
        int parenStart = signature.indexOf('(');
        int parenEnd = signature.lastIndexOf(')');
        String returnSegment = parenStart > 0 ? signature.substring(0, parenStart) : signature;
        String paramSegment = (parenStart >= 0 && parenEnd > parenStart)
                ? signature.substring(parenStart + 1, parenEnd)
                : "";
        for (String entityName : entityClassNames) {
            Pattern wordPattern = Pattern.compile("\\b" + Pattern.quote(entityName) + "\\b");
            if (wordPattern.matcher(returnSegment).find()) {
                return entityName;
            }
            if (paramSegment.contains("@RequestBody") && wordPattern.matcher(paramSegment).find()) {
                return entityName;
            }
        }
        return null;
    }

    private int countWrapperChainOps(List<String> lines, int startIndex) {
        int count = 0;
        int limit = Math.min(lines.size(), startIndex + 25);
        for (int idx = startIndex; idx < limit; idx++) {
            String current = lines.get(idx);
            Matcher matcher = WRAPPER_CHAIN_OP.matcher(current);
            while (matcher.find()) {
                count++;
            }
            if (current.contains(";")) {
                break;
            }
        }
        return count;
    }

    private boolean isIgnored(Path file) {
        String path = file.toString().toLowerCase(Locale.ROOT);
        return path.contains("\\target\\")
                || path.contains("/target/")
                || path.contains("\\src\\test\\")
                || path.contains("/src/test/")
                || path.contains("\\cloudflow-common-static-rules\\")
                || path.contains("/cloudflow-common-static-rules/")
                || path.contains("\\.git\\")
                || path.contains("/.git/")
                || path.contains("\\.claude\\")
                || path.contains("/.claude/")
                || path.contains("\\.idea\\")
                || path.contains("/.idea/");
    }

    private Set<String> loadWhitelist() throws IOException {
        Set<String> whitelist = new HashSet<>();
        try (InputStream inputStream = StaticRuleScanner.class.getClassLoader().getResourceAsStream(CLASSPATH_WHITELIST)) {
            if (inputStream != null) {
                for (String line : new String(inputStream.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                        whitelist.add(trimmed);
                    }
                }
            }
        }
        if (!whitelist.isEmpty()) {
            return whitelist;
        }
        Path legacyFile = root.resolve(".cloudflow-static-rules-whitelist");
        if (!Files.exists(legacyFile)) {
            return whitelist;
        }
        for (String line : Files.readAllLines(legacyFile, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                whitelist.add(trimmed);
            }
        }
        return whitelist;
    }

    private boolean isMethodSignature(String line) {
        return METHOD_SIGNATURE.matcher(line).matches();
    }

    private boolean isMultilineMethodStart(String line) {
        return METHOD_SIGNATURE_START.matcher(line).matches() && !line.contains(")") && !line.endsWith(";");
    }

    private boolean isClassDeclaration(String line) {
        return line.contains(" class ") || line.startsWith("class ")
                || line.contains(" interface ") || line.startsWith("interface ")
                || line.contains(" record ") || line.startsWith("record ");
    }

    private boolean hasAnnotation(List<String> annotations, String annotationName) {
        return annotations.stream().anyMatch(annotation -> annotation.contains(annotationName));
    }

    private boolean hasPermissionGuard(List<String> annotations) {
        boolean hasSaCheckLogin = false;
        boolean hasDomainPermissionChecked = false;
        for (String annotation : annotations) {
            if (annotation.contains("@SaCheckPermission")
                    || annotation.contains("@Inner")
                    || annotation.contains("@SaIgnore")) {
                return true;
            }
            if (annotation.contains("@SaCheckRole") && annotation.contains("\"admin\"")) {
                return true;
            }
            if (annotation.contains("@SaCheckLogin")) {
                hasSaCheckLogin = true;
            }
            if (annotation.contains("@DomainPermissionChecked")) {
                hasDomainPermissionChecked = true;
            }
        }
        return hasSaCheckLogin && hasDomainPermissionChecked;
    }

    private boolean isMappingAnnotation(String annotation) {
        return annotation.contains("@RequestMapping")
                || annotation.contains("@GetMapping")
                || annotation.contains("@PostMapping")
                || annotation.contains("@PutMapping")
                || annotation.contains("@DeleteMapping")
                || annotation.contains("@PatchMapping");
    }

    private boolean isMybatisSqlAnnotation(String line) {
        return MYBATIS_SQL_ANNOTATION.matcher(line).find();
    }

    private boolean isWorkflowInvocationLine(String line) {
        return line.contains(".startProcess(")
                || line.contains(".completeTask(")
                || line.contains(".cancelProcess(")
                || line.contains(".recallProcess(")
                || line.contains("startWorkflow(");
    }

    private int braceDelta(String line) {
        int delta = 0;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '{') {
                delta++;
            } else if (ch == '}') {
                delta--;
            }
        }
        return delta;
    }

    private int parenDelta(String line) {
        int delta = 0;
        boolean inString = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"' && (i == 0 || line.charAt(i - 1) != '\\')) {
                inString = !inString;
            } else if (!inString) {
                if (ch == '(') {
                    delta++;
                } else if (ch == ')') {
                    delta--;
                }
            }
        }
        return delta;
    }

    private boolean isWriteSemantic(String methodSignature, List<String> annotations) {
        String methodName = extractMethodName(methodSignature).toLowerCase(Locale.ROOT);
        String annotationText = String.join(" ", annotations).toLowerCase(Locale.ROOT);
        for (String keyword : WRITE_KEYWORDS) {
            if (methodName.contains(keyword) || annotationText.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean isPublicReadEndpoint(String lowerPath, String methodSignature,
                                         boolean hasPost, boolean hasRate, boolean hasRepeatDisabled) {
        String methodName = extractMethodName(methodSignature).toLowerCase(Locale.ROOT);
        if (lowerPath.endsWith("/healthcontroller.java")) {
            return "health".equals(methodName) || "info".equals(methodName);
        }
        if (lowerPath.endsWith("/workflowcontroller.java")) {
            return "listbusinesstypes".equals(methodName);
        }
        return false;
    }

    private String extractMethodName(String methodSignature) {
        int leftParen = methodSignature.indexOf('(');
        if (leftParen < 0) {
            return methodSignature;
        }
        String before = methodSignature.substring(0, leftParen).trim();
        int lastSpace = before.lastIndexOf(' ');
        if (lastSpace < 0) {
            return before;
        }
        return before.substring(lastSpace + 1);
    }

    private boolean isWhitelisted(Set<String> whitelist, Path file, int line) {
        if (whitelist.isEmpty()) {
            return false;
        }
        String candidate = file.toString().replace('\\', '/') + ":" + line;
        for (String rule : whitelist) {
            if (candidate.contains(rule)) {
                return true;
            }
        }
        return false;
    }

    private String format(Path file, int line, String rule, String snippet) {
        return file + ":" + line + " [" + rule + "] " + snippet;
    }

    private boolean isImmutableLogDeletion(Path file, String line) {
        String lowerPath = file.toString().toLowerCase(Locale.ROOT);
        if (lowerPath.contains("cloudflow-common-static-rules")) {
            return false;
        }
        boolean referencesImmutableLogMapper = line.contains("SysLogMapper")
                || line.contains("SysAuditLogMapper")
                || line.contains("sysLogMapper.delete")
                || line.contains("sysAuditLogMapper.delete");
        boolean referencesGuardedDelete = line.contains(AUDIT_IMMUTABLE_MARKER);
        return referencesImmutableLogMapper && line.contains("delete") && !referencesGuardedDelete;
    }

    private static final class ScanOutcome {
        private final List<String> errors = new ArrayList<>();
        private final List<BaselineWarning> warnings = new ArrayList<>();
    }

    private record BaselineWarning(String rule, String module, String filePath) {
    }
}
