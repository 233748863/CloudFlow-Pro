package com.cloudflow.crm.importing;

import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.excel.importing.ImportColumn;
import com.cloudflow.common.excel.importing.ImportContext;
import com.cloudflow.common.excel.importing.ImportDefinition;
import com.cloudflow.common.excel.importing.ImportError;
import com.cloudflow.common.excel.importing.ImportHandler;
import com.cloudflow.common.excel.importing.ImportKeys;
import com.cloudflow.common.excel.importing.ImportReference;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.mapper.CrmImportMapper;
import com.cloudflow.crm.service.ICrmLeadService;
import com.cloudflow.crm.service.remote.CrmHrSupportHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 线索批量导入处理器：若未指定负责人，创建线索时自动触发 CrmAutoAssignmentEngine 自动派单引擎。
 */
@Component
@RequiredArgsConstructor
public class LeadImport implements ImportDefinition<CrmLead>, ImportHandler<CrmLead> {

    private static final String OWNERS = "LEAD_OWNER";

    private final CrmImportMapper imports;
    private final ICrmLeadService leadService;
    private final CrmHrSupportHelper hrSupport;

    @Override
    public String bizType() {
        return "LEAD";
    }

    @Override
    public String bizName() {
        return "线索";
    }

    @Override
    public String permission() {
        return "crm:lead:import";
    }

    @Override
    public Class<CrmLead> rowClass() {
        return CrmLead.class;
    }

    @Override
    public List<List<String>> uniqueKeys() {
        return List.of(List.of("mobile"));
    }

    @Override
    public List<ImportColumn> columns() {
        return List.of(
                ImportColumn.builder().field("leadName").name("线索名称").required(true).maxLength(120).example("华东制造业数字化线索").build(),
                ImportColumn.builder().field("companyName").name("公司名称").maxLength(120).example("苏州示例精密制造有限公司").build(),
                ImportColumn.builder().field("contactName").name("联系人").required(true).maxLength(64).example("张明").build(),
                ImportColumn.builder().field("mobile").name("手机号").required(true).maxLength(30).example("13800138000").build(),
                ImportColumn.builder().field("phone").name("座机").maxLength(30).example("0512-66668888").build(),
                ImportColumn.builder().field("email").name("邮箱").type(ImportColumn.Type.EMAIL).maxLength(100).example("lead@example.com").build(),
                ImportColumn.builder().field("source").name("线索来源").maxLength(30).options(Map.of(
                        "WEBSITE", "官网", "EXHIBITION", "展会", "REFERRAL", "转介绍", "AD", "广告", "CHANNEL", "渠道", "OTHER", "其他"
                )).example("官网").build(),
                ImportColumn.builder().field("industry").name("行业").maxLength(64).example("高端制造").build(),
                ImportColumn.builder().field("ownerId").name("负责人").type(ImportColumn.Type.REFERENCE).reference(OWNERS).maxLength(100).example("留空则按自动派单规则分配").build(),
                ImportColumn.builder().field("jobTitle").name("职位").maxLength(64).example("信息总监").build(),
                ImportColumn.builder().field("annualRevenue").name("年营收").type(ImportColumn.Type.DECIMAL)
                        .minimum(BigDecimal.ZERO).maximum(new BigDecimal("99999999999999.99")).pattern("[-+]?\\d+(?:\\.\\d{1,2})?").example("50000000.00").build(),
                ImportColumn.builder().field("remark").name("备注").maxLength(500).example("展会收集线索").build()
        );
    }

    @Override
    public void prepare(ImportContext context) {
        List<ImportReference> owners = hrSupport.listActiveOwners().stream()
                .map(owner -> new ImportReference(owner.getEmployeeNo(), owner.getEmployeeName(), owner.getUserId()))
                .toList();
        context.addReferences(OWNERS, owners);
    }

    @Override
    public Set<String> findExistingKeys(List<CrmLead> rows, ImportContext context) {
        List<String> mobiles = rows.stream()
                .map(CrmLead::getMobile)
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        if (mobiles.isEmpty()) {
            return Set.of();
        }
        return imports.existingLeadMobiles(context.getTenantId(), mobiles).stream()
                .map(mobile -> ImportKeys.forFields(uniqueKeys().get(0), mobile))
                .collect(Collectors.toSet());
    }

    @Override
    public List<ImportError> validateRow(CrmLead row, int rowNo, ImportContext context) {
        if (!StringUtils.hasText(row.getLeadName())) {
            return List.of(new ImportError(rowNo, "leadName", "线索名称", "BUSINESS", "线索名称不能为空"));
        }
        return List.of();
    }

    @Override
    public void importRow(CrmLead row, int rowNo, ImportContext context) {
        if (!leadService.createLead(row)) {
            throw new ServiceException("线索保存失败");
        }
    }
}
