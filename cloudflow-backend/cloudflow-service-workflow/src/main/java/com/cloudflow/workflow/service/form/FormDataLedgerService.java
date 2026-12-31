package com.cloudflow.workflow.service.form;

import cn.idev.excel.FastExcel;
import cn.idev.excel.context.AnalysisContext;
import cn.idev.excel.event.AnalysisEventListener;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.SubTableColumn;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormRecordQuery;
import com.cloudflow.workflow.domain.entity.WfForm;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.enums.MaskRule;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormLedgerColumnVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormLedgerResponseVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormLedgerRowVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.SubTableParseVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfFormMapper;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 独立低代码表单数据台账查询、脱敏 Excel 导出与明细子表 Excel 模板/批量导入解析服务。
 */
@Service
@RequiredArgsConstructor
public class FormDataLedgerService {

    private final WfFormMapper formMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final WfInstanceMapper instanceMapper;
    private final FormSchemaValidator schemaValidator;
    private final ObjectMapper objectMapper;

    public FormLedgerResponseVO queryRecords(Long tenantId, String formId, FormRecordQuery query) {
        WfForm form = requireForm(tenantId, formId);
        FormSchemaDsl schema = loadLatestSchema(tenantId, formId);
        List<FormItemDef> fields = schemaValidator.flattenInputItems(schema);

        int pageNum = query != null && query.getPageNum() != null ? Math.max(1, query.getPageNum()) : 1;
        int pageSize = query != null && query.getPageSize() != null ? Math.min(200, Math.max(1, query.getPageSize())) : 20;
        Page<WfInstance> page = new Page<>(pageNum, pageSize);
        IPage<WfInstance> result = instanceMapper.selectFormLedgerPage(
                page, tenantId, formId,
                query != null ? query.getStatus() : null,
                query != null ? query.getKeyword() : null,
                query != null ? query.getStartDateFrom() : null,
                query != null ? query.getStartDateTo() : null);

        FormLedgerResponseVO vo = new FormLedgerResponseVO();
        vo.setFormId(form.getFormId());
        vo.setFormName(form.getFormName());
        vo.setPageNum(pageNum);
        vo.setPageSize(pageSize);

        for (FormItemDef item : fields) {
            if (item.getId() == null || "sub-table".equalsIgnoreCase(item.getType())) {
                continue;
            }
            FormLedgerColumnVO col = new FormLedgerColumnVO();
            col.setFieldId(item.getId());
            col.setLabel(item.getLabel());
            col.setType(item.getType());
            vo.getColumns().add(col);
        }

        Map<String, String> fieldFilters = query != null ? query.getFieldFilters() : null;
        List<FormLedgerRowVO> rows = new ArrayList<>();
        for (WfInstance inst : result.getRecords()) {
            Map<String, Object> raw = readMap(inst.getFormDataJson());
            if (!matchesFieldFilters(raw, fieldFilters)) {
                continue;
            }
            FormLedgerRowVO row = new FormLedgerRowVO();
            row.setInstanceId(inst.getInstanceId());
            row.setProcessNo(inst.getProcessNo());
            row.setTitle(inst.getTitle());
            row.setStatus(inst.getStatus());
            row.setStartUserName(inst.getStartUserName());
            row.setStartTime(inst.getStartTime());
            row.setEndTime(inst.getEndTime());
            for (FormItemDef item : fields) {
                if (item.getId() == null) {
                    continue;
                }
                MaskRule mask = MaskRule.parseOrDefault(item.getDefaultMaskRule());
                Object val = raw.get(item.getId());
                row.getValues().put(item.getId(), mask == MaskRule.NONE ? val : mask.apply(val));
            }
            rows.add(row);
        }
        vo.setItems(rows);
        vo.setTotal(fieldFilters == null || fieldFilters.isEmpty() ? result.getTotal() : rows.size());
        return vo;
    }

    public void exportRecordsExcel(Long tenantId, String formId, FormRecordQuery query, HttpServletResponse response) {
        FormRecordQuery exportQuery = query != null ? query : new FormRecordQuery();
        exportQuery.setPageNum(1);
        exportQuery.setPageSize(2000);
        FormLedgerResponseVO ledger = queryRecords(tenantId, formId, exportQuery);

        List<List<String>> head = new ArrayList<>();
        head.add(List.of("流程单号"));
        head.add(List.of("申请标题"));
        head.add(List.of("审批状态"));
        head.add(List.of("发起人"));
        head.add(List.of("发起时间"));

        List<FormLedgerColumnVO> exportCols = new ArrayList<>();
        List<String> selectedIds = exportQuery.getExportFieldIds();
        for (FormLedgerColumnVO col : ledger.getColumns()) {
            if (selectedIds == null || selectedIds.isEmpty() || selectedIds.contains(col.getFieldId())) {
                exportCols.add(col);
                head.add(List.of(col.getLabel() != null ? col.getLabel() : col.getFieldId()));
            }
        }

        List<List<Object>> rows = new ArrayList<>();
        for (FormLedgerRowVO item : ledger.getItems()) {
            List<Object> row = new ArrayList<>();
            row.add(item.getProcessNo());
            row.add(item.getTitle());
            row.add(item.getStatus());
            row.add(item.getStartUserName());
            row.add(item.getStartTime() != null ? item.getStartTime().toString().replace("T", " ") : "");
            for (FormLedgerColumnVO col : exportCols) {
                Object val = item.getValues().get(col.getFieldId());
                row.add(val == null ? "" : String.valueOf(val));
            }
            rows.add(row);
        }

        writeExcelResponse(response, ledger.getFormName() + "-数据台账.xlsx", "表单数据台账", head, rows);
    }

    public void downloadSubTableTemplate(Long tenantId, String formId, String fieldId, HttpServletResponse response) {
        FormItemDef subTable = findSubTable(tenantId, formId, fieldId);
        List<List<String>> head = new ArrayList<>();
        for (SubTableColumn col : subTable.getColumns()) {
            String title = col.getLabel() + (Boolean.TRUE.equals(col.getRequired()) ? " *" : "");
            head.add(List.of(title));
        }
        writeExcelResponse(response, subTable.getLabel() + "-导入模板.xlsx", "明细模板", head, List.of());
    }

    public SubTableParseVO parseSubTableExcel(Long tenantId, String formId, String fieldId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw WorkflowException.validationError("请上传有效的 Excel 文件");
        }
        FormItemDef subTable = findSubTable(tenantId, formId, fieldId);
        List<SubTableColumn> cols = subTable.getColumns();
        SubTableParseVO vo = new SubTableParseVO();
        int maxRows = subTable.getMaxRows() != null ? subTable.getMaxRows() : 200;

        try {
            FastExcel.read(file.getInputStream(), new AnalysisEventListener<Map<Integer, String>>() {
                private int rowNum = 1;

                @Override
                public void invoke(Map<Integer, String> data, AnalysisContext context) {
                    rowNum++;
                    if (vo.getRows().size() >= maxRows) {
                        vo.getErrors().add("超出明细表最大行数上限(" + maxRows + "行)，后续行已忽略");
                        return;
                    }
                    vo.setTotalRows(vo.getTotalRows() + 1);
                    Map<String, Object> parsedRow = new LinkedHashMap<>();
                    boolean rowValid = true;
                    for (int i = 0; i < cols.size(); i++) {
                        SubTableColumn col = cols.get(i);
                        String rawCell = data.get(i);
                        String trimmed = rawCell != null ? rawCell.trim() : "";
                        if (Boolean.TRUE.equals(col.getRequired()) && trimmed.isEmpty()) {
                            vo.getErrors().add("第 " + rowNum + " 行「" + col.getLabel() + "」为必填项");
                            rowValid = false;
                            continue;
                        }
                        if (!trimmed.isEmpty() && ("number".equalsIgnoreCase(col.getType()) || "money".equalsIgnoreCase(col.getType()))) {
                            try {
                                parsedRow.put(col.getId(), new BigDecimal(trimmed.replace(",", "")));
                            } catch (NumberFormatException ex) {
                                vo.getErrors().add("第 " + rowNum + " 行「" + col.getLabel() + "」不是合法数值: " + trimmed);
                                rowValid = false;
                            }
                        } else {
                            parsedRow.put(col.getId(), trimmed);
                        }
                    }
                    if (rowValid) {
                        vo.getRows().add(parsedRow);
                        vo.setValidRows(vo.getValidRows() + 1);
                    }
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                }
            }).sheet().doRead();
        } catch (IOException ex) {
            throw WorkflowException.validationError("读取明细 Excel 文件失败: " + ex.getMessage());
        }
        return vo;
    }

    private FormItemDef findSubTable(Long tenantId, String formId, String fieldId) {
        FormSchemaDsl schema = loadLatestSchema(tenantId, formId);
        for (FormItemDef item : schemaValidator.flattenInputItems(schema)) {
            if (fieldId.equals(item.getId()) && "sub-table".equalsIgnoreCase(item.getType())) {
                return item;
            }
        }
        throw WorkflowException.notFound("表单中不存在指定明细子表字段: " + fieldId);
    }

    private WfForm requireForm(Long tenantId, String formId) {
        WfForm form = formMapper.selectByTenantAndId(tenantId, formId);
        if (form == null) {
            throw WorkflowException.notFound("表单不存在: " + formId);
        }
        return form;
    }

    private FormSchemaDsl loadLatestSchema(Long tenantId, String formId) {
        WfFormVersion ver = formVersionMapper.selectLatestByFormId(tenantId, formId);
        return ver != null ? schemaValidator.parse(ver.getSchemaJson()) : new FormSchemaDsl();
    }

    private boolean matchesFieldFilters(Map<String, Object> raw, Map<String, String> filters) {
        if (filters == null || filters.isEmpty()) {
            return true;
        }
        for (Map.Entry<String, String> entry : filters.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isBlank()) {
                continue;
            }
            Object actual = raw.get(entry.getKey());
            if (actual == null || !String.valueOf(actual).toLowerCase().contains(entry.getValue().trim().toLowerCase())) {
                return false;
            }
        }
        return true;
    }

    private void writeExcelResponse(HttpServletResponse response, String filename, String sheetName,
                                    List<List<String>> head, List<List<Object>> rows) {
        try {
            String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + encoded);
            FastExcel.write(response.getOutputStream()).head(head).sheet(sheetName).doWrite(rows);
        } catch (IOException ex) {
            throw WorkflowException.invalidState("导出 Excel 失败: " + ex.getMessage());
        }
    }

    private Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ignored) {
            return Map.of();
        }
    }
}
