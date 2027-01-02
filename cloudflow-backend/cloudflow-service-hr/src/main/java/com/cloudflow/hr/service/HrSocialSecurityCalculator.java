package com.cloudflow.hr.service;

import com.cloudflow.hr.domain.entity.HrBenefitScheme;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 多城市五险一金分险种核算引擎。
 * 支持：
 * 1. 从 HrBenefitScheme.benefitConfig.items 读取自定义分险种上下限与比例；
 * 2. 按城市名自动匹配内置标准基数上下限与五险一金比例（上海/北京/深圳/广州/杭州/默认）；
 * 3. 兼容存量单比例配置（personalRate / companyRate），保留上下限裁剪。
 */
public final class HrSocialSecurityCalculator {

    public record InsuranceRule(
            String code,
            String name,
            BigDecimal baseMin,
            BigDecimal baseMax,
            BigDecimal personalRate,
            BigDecimal companyRate,
            BigDecimal personalFixed,
            BigDecimal companyFixed) {
    }

    public record ItemBreakdown(
            String code,
            String name,
            BigDecimal declaredBase,
            BigDecimal effectiveBase,
            BigDecimal baseMin,
            BigDecimal baseMax,
            BigDecimal personalRate,
            BigDecimal companyRate,
            BigDecimal personalAmount,
            BigDecimal companyAmount) {
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("code", code);
            map.put("name", name);
            map.put("declaredBase", declaredBase);
            map.put("effectiveBase", effectiveBase);
            map.put("baseMin", baseMin);
            map.put("baseMax", baseMax);
            map.put("personalRate", personalRate);
            map.put("companyRate", companyRate);
            map.put("personalAmount", personalAmount);
            map.put("companyAmount", companyAmount);
            return map;
        }
    }

    public record CalculationResult(
            String city,
            BigDecimal declaredBase,
            BigDecimal personalTotal,
            BigDecimal companyTotal,
            List<ItemBreakdown> items) {
        public List<Map<String, Object>> toItemMaps() {
            List<Map<String, Object>> list = new ArrayList<>(items.size());
            for (ItemBreakdown item : items) {
                list.add(item.toMap());
            }
            return list;
        }
    }

    private HrSocialSecurityCalculator() {
    }

    public static CalculationResult calculate(HrBenefitScheme scheme, BigDecimal declaredBase) {
        BigDecimal safeBase = declaredBase == null || declaredBase.signum() < 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : declaredBase.setScale(2, RoundingMode.HALF_UP);
        String city = scheme != null && StringUtils.hasText(scheme.getCity()) ? scheme.getCity().trim() : "默认";
        JsonNode config = scheme == null ? null : scheme.getBenefitConfig();

        if (config != null && config.has("items") && config.get("items").isArray() && !config.get("items").isEmpty()) {
            List<InsuranceRule> customRules = parseCustomRules(config.get("items"));
            return evaluate(city, safeBase, customRules);
        }

        if (config != null && (config.has("personalRate") || config.has("companyRate"))) {
            BigDecimal pRate = decimal(config, "personalRate", new BigDecimal("0.105"));
            BigDecimal cRate = decimal(config, "companyRate", new BigDecimal("0.28"));
            BigDecimal baseMin = decimal(config, "baseMin", BigDecimal.ZERO);
            BigDecimal baseMax = decimal(config, "baseMax", new BigDecimal("999999.99"));
            InsuranceRule single = new InsuranceRule(
                    scheme != null && StringUtils.hasText(scheme.getSchemeCode()) ? scheme.getSchemeCode() : "SOCIAL_ALL",
                    scheme != null && StringUtils.hasText(scheme.getSchemeName()) ? scheme.getSchemeName() : "五险一金综合",
                    baseMin, baseMax, pRate, cRate, BigDecimal.ZERO, BigDecimal.ZERO);
            return evaluate(city, safeBase, List.of(single));
        }

        return evaluate(city, safeBase, presetRulesForCity(city));
    }

    public static CalculationResult calculateForCity(String city, BigDecimal declaredBase) {
        BigDecimal safeBase = declaredBase == null || declaredBase.signum() < 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : declaredBase.setScale(2, RoundingMode.HALF_UP);
        String normalizedCity = StringUtils.hasText(city) ? city.trim() : "默认";
        return evaluate(normalizedCity, safeBase, presetRulesForCity(normalizedCity));
    }

    public static CalculationResult evaluate(String city, BigDecimal declaredBase, List<InsuranceRule> rules) {
        BigDecimal personalTotal = BigDecimal.ZERO;
        BigDecimal companyTotal = BigDecimal.ZERO;
        List<ItemBreakdown> breakdowns = new ArrayList<>();
        for (InsuranceRule rule : rules) {
            BigDecimal effectiveBase = clamp(declaredBase, rule.baseMin(), rule.baseMax());
            BigDecimal personal = effectiveBase.multiply(rule.personalRate())
                    .add(rule.personalFixed() == null ? BigDecimal.ZERO : rule.personalFixed())
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal company = effectiveBase.multiply(rule.companyRate())
                    .add(rule.companyFixed() == null ? BigDecimal.ZERO : rule.companyFixed())
                    .setScale(2, RoundingMode.HALF_UP);
            personalTotal = personalTotal.add(personal);
            companyTotal = companyTotal.add(company);
            breakdowns.add(new ItemBreakdown(
                    rule.code(), rule.name(), declaredBase, effectiveBase,
                    rule.baseMin(), rule.baseMax(),
                    rule.personalRate(), rule.companyRate(),
                    personal, company));
        }
        return new CalculationResult(
                city,
                declaredBase,
                personalTotal.setScale(2, RoundingMode.HALF_UP),
                companyTotal.setScale(2, RoundingMode.HALF_UP),
                breakdowns);
    }

    public static List<InsuranceRule> presetRulesForCity(String city) {
        String key = city == null ? "" : city.trim().toLowerCase(Locale.ROOT);
        if (key.contains("上海") || key.contains("shanghai")) {
            return List.of(
                    rule("PENSION", "养老保险", "7384", "36921", "0.08", "0.16", "0", "0"),
                    rule("MEDICAL", "医疗保险", "7384", "36921", "0.02", "0.09", "0", "0"),
                    rule("UNEMPLOYMENT", "失业保险", "7384", "36921", "0.005", "0.005", "0", "0"),
                    rule("INJURY", "工伤保险", "7384", "36921", "0", "0.002", "0", "0"),
                    rule("MATERNITY", "生育保险", "7384", "36921", "0", "0.01", "0", "0"),
                    rule("HOUSING_FUND", "住房公积金", "2690", "36921", "0.07", "0.07", "0", "0"));
        }
        if (key.contains("北京") || key.contains("beijing")) {
            return List.of(
                    rule("PENSION", "养老保险", "6821", "35283", "0.08", "0.16", "0", "0"),
                    rule("MEDICAL", "医疗保险", "6821", "35283", "0.02", "0.098", "3", "0"),
                    rule("UNEMPLOYMENT", "失业保险", "6821", "35283", "0.005", "0.005", "0", "0"),
                    rule("INJURY", "工伤保险", "6821", "35283", "0", "0.004", "0", "0"),
                    rule("MATERNITY", "生育保险", "6821", "35283", "0", "0", "0", "0"),
                    rule("HOUSING_FUND", "住房公积金", "2420", "35283", "0.12", "0.12", "0", "0"));
        }
        if (key.contains("深圳") || key.contains("shenzhen")) {
            return List.of(
                    rule("PENSION", "养老保险", "4492", "27501", "0.08", "0.15", "0", "0"),
                    rule("MEDICAL", "医疗保险", "6733", "33666", "0.02", "0.06", "0", "0"),
                    rule("UNEMPLOYMENT", "失业保险", "2360", "2360", "0.002", "0.008", "0", "0"),
                    rule("INJURY", "工伤保险", "2360", "27501", "0", "0.002", "0", "0"),
                    rule("MATERNITY", "生育保险", "6733", "33666", "0", "0.005", "0", "0"),
                    rule("HOUSING_FUND", "住房公积金", "2360", "41250", "0.05", "0.05", "0", "0"));
        }
        if (key.contains("广州") || key.contains("guangzhou")) {
            return List.of(
                    rule("PENSION", "养老保险", "5510", "27501", "0.08", "0.15", "0", "0"),
                    rule("MEDICAL", "医疗保险", "6236", "31179", "0.02", "0.065", "0", "0"),
                    rule("UNEMPLOYMENT", "失业保险", "2300", "38082", "0.002", "0.008", "0", "0"),
                    rule("INJURY", "工伤保险", "2300", "38082", "0", "0.002", "0", "0"),
                    rule("MATERNITY", "生育保险", "6236", "31179", "0", "0.0085", "0", "0"),
                    rule("HOUSING_FUND", "住房公积金", "2300", "39579", "0.05", "0.05", "0", "0"));
        }
        if (key.contains("杭州") || key.contains("hangzhou")) {
            return List.of(
                    rule("PENSION", "养老保险", "4812", "24930", "0.08", "0.15", "0", "0"),
                    rule("MEDICAL", "医疗保险", "4812", "24930", "0.02", "0.095", "0", "0"),
                    rule("UNEMPLOYMENT", "失业保险", "4812", "24930", "0.005", "0.005", "0", "0"),
                    rule("INJURY", "工伤保险", "4812", "24930", "0", "0.002", "0", "0"),
                    rule("MATERNITY", "生育保险", "4812", "24930", "0", "0", "0", "0"),
                    rule("HOUSING_FUND", "住房公积金", "2490", "39530", "0.12", "0.12", "0", "0"));
        }
        return List.of(
                rule("PENSION", "养老保险", "4500", "30000", "0.08", "0.16", "0", "0"),
                rule("MEDICAL", "医疗保险", "4500", "30000", "0.02", "0.08", "0", "0"),
                rule("UNEMPLOYMENT", "失业保险", "4500", "30000", "0.005", "0.005", "0", "0"),
                rule("INJURY", "工伤保险", "4500", "30000", "0", "0.002", "0", "0"),
                rule("MATERNITY", "生育保险", "4500", "30000", "0", "0.008", "0", "0"),
                rule("HOUSING_FUND", "住房公积金", "2500", "30000", "0.07", "0.07", "0", "0"));
    }

    private static List<InsuranceRule> parseCustomRules(JsonNode arrayNode) {
        List<InsuranceRule> rules = new ArrayList<>();
        for (JsonNode item : arrayNode) {
            if (item == null || !item.isObject()) {
                continue;
            }
            String code = item.path("code").asText("ITEM");
            String name = item.path("name").asText(code);
            BigDecimal min = decimal(item, "baseMin", BigDecimal.ZERO);
            BigDecimal max = decimal(item, "baseMax", new BigDecimal("999999.99"));
            BigDecimal pRate = decimal(item, "personalRate", BigDecimal.ZERO);
            BigDecimal cRate = decimal(item, "companyRate", BigDecimal.ZERO);
            BigDecimal pFixed = decimal(item, "personalFixed", BigDecimal.ZERO);
            BigDecimal cFixed = decimal(item, "companyFixed", BigDecimal.ZERO);
            rules.add(new InsuranceRule(code, name, min, max, pRate, cRate, pFixed, cFixed));
        }
        return rules;
    }

    private static InsuranceRule rule(String code, String name, String min, String max,
                                      String pRate, String cRate, String pFixed, String cFixed) {
        return new InsuranceRule(
                code, name,
                new BigDecimal(min), new BigDecimal(max),
                new BigDecimal(pRate), new BigDecimal(cRate),
                new BigDecimal(pFixed), new BigDecimal(cFixed));
    }

    private static BigDecimal clamp(BigDecimal value, BigDecimal min, BigDecimal max) {
        if (value == null || value.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal clamped = value;
        if (min != null && clamped.compareTo(min) < 0) {
            clamped = min;
        }
        if (max != null && max.signum() > 0 && clamped.compareTo(max) > 0) {
            clamped = max;
        }
        return clamped.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal decimal(JsonNode node, String field, BigDecimal fallback) {
        if (node == null || !node.has(field) || node.get(field).isNull()) {
            return fallback;
        }
        try {
            return new BigDecimal(node.get(field).asText());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
