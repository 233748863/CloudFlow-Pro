package com.cloudflow.auth.printing;

import com.cloudflow.auth.domain.SysPrintTemplate;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BusinessPrintDefaultTemplatesTest {
    private static final List<String> TEMPLATE_CODES = List.of(
            "TPL_SALARY_SLIP_DEFAULT",
            "TPL_CERTIFICATE_DEFAULT",
            "TPL_EXPENSE_CLAIM_DEFAULT",
            "TPL_PURCHASE_ORDER_DEFAULT"
    );

    private final PrintTemplateRenderer htmlRenderer = new PrintTemplateRenderer();
    private final PrintPdfRenderer pdfRenderer = new PrintPdfRenderer();
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void allFourBusinessTemplatesInSeedRenderHtmlAndPdfWithEscaping() throws Exception {
        Path seedPath = Path.of("..", "db", "06.cloudflow-business-seed.sql").normalize();
        if (!Files.exists(seedPath)) {
            seedPath = Path.of("cloudflow-backend", "db", "06.cloudflow-business-seed.sql").normalize();
        }
        String sql = Files.readString(seedPath, StandardCharsets.UTF_8);
        Map<String, SeededTemplate> templates = extractTemplates(sql);

        assertTrue(templates.containsKey("SALARY_SLIP"));
        assertTrue(templates.containsKey("CERTIFICATE"));
        assertTrue(templates.containsKey("EXPENSE_CLAIM"));
        assertTrue(templates.containsKey("PURCHASE_ORDER"));

        verifyTemplate(templates.get("SALARY_SLIP"), salarySlipData(), "2026-12", "18,500.00", "壹万捌仟伍佰元整");
        verifyTemplate(templates.get("CERTIFICATE"), certificateData(), "在职证明", "张明远", "研发中心");
        verifyTemplate(templates.get("EXPENSE_CLAIM"), expenseClaimData(), "EXP-20261230-001", "2,450.50", "贰仟肆佰伍拾元伍角");
        verifyTemplate(templates.get("PURCHASE_ORDER"), purchaseOrderData(), "PO-20261230-008", "12,800.00", "壹万贰仟捌佰元整");
    }

    private void verifyTemplate(
            SeededTemplate seeded,
            Map<String, Object> payload,
            String... expectedFragments) throws Exception {
        assertNotNull(seeded);
        JsonNode declare = json.readTree(seeded.variablesDeclare());
        assertTrue(declare.isObject() && declare.size() >= 6);

        String renderedHtml = htmlRenderer.render(seeded.html(), payload);
        for (String fragment : expectedFragments) {
            assertTrue(renderedHtml.contains(fragment),
                    "模板 " + seeded.code() + " 渲染结果缺少预期内容: " + fragment);
        }
        assertFalse(renderedHtml.contains("<script>alert(1)</script>"),
                "模板 " + seeded.code() + " 必须对用户输入执行 HTML 自动转义");

        byte[] pdfBytes = pdfRenderer.render(renderedHtml, seeded.toEntity());
        assertTrue(pdfBytes.length > 2000, "模板 " + seeded.code() + " 生成的 PDF 字节数异常偏小");
        String header = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertTrue("%PDF-".equals(header), "模板 " + seeded.code() + " 输出须以 %PDF- 开头");
    }

    private Map<String, SeededTemplate> extractTemplates(String sql) {
        Map<String, SeededTemplate> result = new LinkedHashMap<>();
        for (String code : TEMPLATE_CODES) {
            String marker = "'" + code + "'";
            int pos = sql.indexOf(marker);
            assertTrue(pos >= 0, "种子 SQL 中未找到模板编码: " + code);
            SqlCursor cursor = new SqlCursor(sql, pos);
            String parsedCode = cursor.nextQuoted();
            cursor.nextQuoted(); // template_name
            String bizType = cursor.nextQuoted();
            cursor.nextQuoted(); // template_format
            cursor.nextQuoted(); // output_format
            String html = cursor.nextQuoted();
            cursor.nextQuoted(); // paper_size
            cursor.nextQuoted(); // orientation
            String marginsBlock = sql.substring(cursor.index, sql.indexOf('\'', cursor.index));
            String[] numericTokens = marginsBlock.replace("NULL", "").replace(",", " ").trim().split("\\s+");
            BigDecimal marginTop = new BigDecimal(numericTokens[0]);
            BigDecimal marginBottom = new BigDecimal(numericTokens[1]);
            BigDecimal marginLeft = new BigDecimal(numericTokens[2]);
            BigDecimal marginRight = new BigDecimal(numericTokens[3]);
            String variablesDeclare = cursor.nextQuoted();
            result.put(bizType, new SeededTemplate(
                    parsedCode, bizType, html, variablesDeclare, marginTop, marginBottom, marginLeft, marginRight));
        }
        return result;
    }

    private static final class SqlCursor {
        private final String sql;
        private int index;

        private SqlCursor(String sql, int start) {
            this.sql = sql;
            this.index = start;
        }

        private String nextQuoted() {
            int open = sql.indexOf('\'', index);
            if (open < 0) {
                throw new IllegalStateException("未找到 SQL 字符串起始单引号");
            }
            StringBuilder value = new StringBuilder();
            int cursor = open + 1;
            while (cursor < sql.length()) {
                char ch = sql.charAt(cursor);
                if (ch == '\'') {
                    if (cursor + 1 < sql.length() && sql.charAt(cursor + 1) == '\'') {
                        value.append('\'');
                        cursor += 2;
                        continue;
                    }
                    index = cursor + 1;
                    return value.toString();
                }
                value.append(ch);
                cursor++;
            }
            throw new IllegalStateException("SQL 字符串单引号未闭合");
        }
    }

    private static Map<String, Object> salarySlipData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("periodMonth", "2026-12");
        data.put("employeeId", 10025L);
        data.put("payDate", LocalDate.of(2026, 12, 25));
        data.put("status", "PAID");
        data.put("grossTotal", new BigDecimal("22000.00"));
        data.put("benefitAmount", new BigDecimal("2300.00"));
        data.put("taxAmount", new BigDecimal("1200.00"));
        data.put("deductionTotal", new BigDecimal("3500.00"));
        data.put("netTotal", new BigDecimal("18500.00"));
        data.put("components", List.of(
                Map.of("salaryComponentName", "基本工资", "type", "EARNING", "amount", new BigDecimal("18000.00")),
                Map.of("name", "绩效奖金<script>alert(1)</script>", "type", "EARNING", "amount", new BigDecimal("4000.00")),
                Map.of("salaryComponentName", "五险一金个人部分", "type", "DEDUCTION", "amount", new BigDecimal("2300.00"))
        ));
        return data;
    }

    private static Map<String, Object> certificateData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("title", "在职证明");
        data.put("recipientOrg", "中国建设银行<script>alert(1)</script>");
        data.put("employeeName", "张明远");
        data.put("employeeNo", "EMP-2026-088");
        data.put("deptName", "研发中心");
        data.put("positionName", "高级后端工程师");
        data.put("body", "该员工在职期间表现良好，本证明用于办理个人住房按揭贷款，呈递贵单位。");
        data.put("purpose", "个人住房贷款申请");
        data.put("copies", 2);
        data.put("companyName", "CloudFlow 科技有限公司");
        data.put("issueDate", "2026-12-30");
        return data;
    }

    private static Map<String, Object> expenseClaimData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("claimNo", "EXP-20261230-001");
        data.put("userName", "李晨");
        data.put("deptName", "华东销售部");
        data.put("category", "TRAVEL");
        data.put("projectName", "核心平台交付项目");
        data.put("budgetSubjectName", "差旅费");
        data.put("status", "APPROVED");
        data.put("description", "上海客户拜访差旅报销<script>alert(1)</script>");
        data.put("createTime", LocalDateTime.of(2026, 12, 29, 14, 30, 0));
        data.put("totalAmount", new BigDecimal("2450.50"));
        data.put("exceededStandard", 1);
        data.put("exceededAmount", new BigDecimal("150.00"));
        data.put("budgetExceeded", 0);
        data.put("budgetExceededAmount", BigDecimal.ZERO);
        data.put("items", List.of(
                Map.of("expenseDate", LocalDate.of(2026, 12, 27), "expenseType", "TRANSPORT", "city", "上海",
                        "description", "往返高铁票", "budgetSubjectName", "差旅费", "amount", new BigDecimal("1106.00")),
                Map.of("expenseDate", LocalDate.of(2026, 12, 28), "expenseType", "HOTEL", "city", "上海",
                        "description", "商务酒店住宿2晚", "budgetSubjectName", "差旅费", "amount", new BigDecimal("1344.50"))
        ));
        return data;
    }

    private static Map<String, Object> purchaseOrderData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("purchaseNo", "PO-20261230-008");
        data.put("userName", "王子涵");
        data.put("deptName", "行政采购部");
        data.put("expectedDate", LocalDateTime.of(2027, 1, 10, 18, 0, 0));
        data.put("supplierName", "杭州星辰办公设备有限公司");
        data.put("supplierContact", "陈经理");
        data.put("supplierPhone", "13800138009");
        data.put("supplierBank", "招商银行杭州分行");
        data.put("supplierAccount", "571900012345678");
        data.put("budgetSubjectName", "办公设备采购");
        data.put("projectName", "2027年办公扩容");
        data.put("status", "APPROVED");
        data.put("paymentStatus", "UNPAID");
        data.put("reason", "研发中心新增工位采购显示器<script>alert(1)</script>");
        data.put("createTime", LocalDateTime.of(2026, 12, 28, 10, 0, 0));
        data.put("totalAmount", new BigDecimal("12800.00"));
        data.put("items", List.of(
                Map.of("consumableName", "27寸4K显示器", "model", "U2723QE", "unit", "台",
                        "quantity", 4, "unitPrice", new BigDecimal("3200.00"), "amount", new BigDecimal("12800.00"))
        ));
        return data;
    }

    private record SeededTemplate(
            String code,
            String bizType,
            String html,
            String variablesDeclare,
            BigDecimal marginTop,
            BigDecimal marginBottom,
            BigDecimal marginLeft,
            BigDecimal marginRight) {
        private SysPrintTemplate toEntity() {
            SysPrintTemplate entity = new SysPrintTemplate();
            entity.setTemplateCode(code);
            entity.setBizType(bizType);
            entity.setPaperSize("A4");
            entity.setOrientation("PORTRAIT");
            entity.setMarginTop(marginTop);
            entity.setMarginBottom(marginBottom);
            entity.setMarginLeft(marginLeft);
            entity.setMarginRight(marginRight);
            return entity;
        }
    }
}
