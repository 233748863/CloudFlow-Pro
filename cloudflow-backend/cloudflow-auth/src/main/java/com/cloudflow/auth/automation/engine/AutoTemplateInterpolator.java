package com.cloudflow.auth.automation.engine;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 自动化受控变量插值器：仅支持 {{trigger.fieldName}} / {{fieldName}} 纯路径取值替换，严禁脚本求值。
 */
public final class AutoTemplateInterpolator {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.]{1,128})\\s*}}");

    private AutoTemplateInterpolator() {
    }

    public static String render(String template, JsonNode payloadRoot) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String path = matcher.group(1);
            JsonNode resolved = AutoConditionEvaluator.resolveField(payloadRoot, path);
            String replacement = (resolved == null || resolved.isNull() || resolved.isMissingNode())
                    ? ""
                    : resolved.asText();
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }
}
