package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.oa.domain.OaContractTemplate;
import com.cloudflow.oa.domain.vo.ContractTemplateVO;
import com.cloudflow.oa.mapper.OaContractTemplateMapper;
import com.cloudflow.oa.service.IOaContractTemplateService;
import com.cloudflow.common.audit.annotation.Audit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * OA-P0-2 合同模板服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaContractTemplateServiceImpl implements IOaContractTemplateService {

    private static final Pattern VAR_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\}\\}");

    private final OaContractTemplateMapper templateMapper;

    @Override
    public Page<ContractTemplateVO> page(String keyword, String category, String status,
                                         Integer pageNum, Integer pageSize) {
        Page<OaContractTemplate> raw = templateMapper.selectTemplatePage(
                new Page<>(pageNum, pageSize),
                StringUtils.hasText(keyword) ? keyword : null,
                StringUtils.hasText(category) ? category : null,
                StringUtils.hasText(status) ? status : null);
        List<ContractTemplateVO> items = raw.getRecords().stream().map(ContractTemplateVO::from).toList();
        populateUsage(items);
        Page<ContractTemplateVO> result = new Page<>(raw.getCurrent(), raw.getSize(), raw.getTotal());
        result.setRecords(items);
        return result;
    }

    @Override
    public List<ContractTemplateVO> listActive(String category) {
        List<ContractTemplateVO> templates = templateMapper.selectActiveList(
                StringUtils.hasText(category) ? category : null).stream()
                .map(ContractTemplateVO::from).toList();
        populateUsage(templates);
        return templates;
    }

    @Override
    public ContractTemplateVO getById(Long id) {
        if (id == null) {
            return null;
        }
        OaContractTemplate template = templateMapper.selectById(id);
        if (template == null) {
            return null;
        }
        ContractTemplateVO vo = ContractTemplateVO.from(template);
        populateUsage(List.of(vo));
        return vo;
    }

    @Override
    @Transactional
    public boolean save(OaContractTemplate template) {
        if (template == null || !StringUtils.hasText(template.getTemplateName())) {
            throw new IllegalArgumentException("模板名称必填");
        }
        template.setTenantId(OaRecordSupport.tenantId());
        if (!StringUtils.hasText(template.getStatus())) {
            template.setStatus("ACTIVE");
        }
        template.setCreateBy(UserContext.getUserName());
        template.setUpdateBy(UserContext.getUserName());
        return templateMapper.insert(template) > 0;
    }

    @Override
    @Transactional
    @Audit(name = "更新合同模板", diff = true, highRisk = true)
    public boolean update(OaContractTemplate template) {
        if (template == null || template.getId() == null) {
            throw new IllegalArgumentException("模板 ID 必填");
        }
        template.setTenantId(OaRecordSupport.tenantId());
        template.setUpdateBy(UserContext.getUserName());
        template.setUpdateTime(LocalDateTime.now());
        return templateMapper.updateById(template) > 0;
    }

    @Override
    @Transactional
    @Audit(name = "删除合同模板", highRisk = true)
    public boolean remove(Long id) {
        if (id == null) {
            return false;
        }
        OaContractTemplate template = templateMapper.selectById(id);
        if (template == null) {
            return false;
        }
        return templateMapper.softDeleteByVersion(
                id,
                OaRecordSupport.tenantId(),
                template.getVersion(),
                template.getVersion() + 1,
                UserContext.getUserName(),
                LocalDateTime.now()) > 0;
    }

    @Override
    public String renderContent(Long id, Map<String, Object> variables) {
        OaContractTemplate template = templateMapper.selectById(id);
        if (template == null || !StringUtils.hasText(template.getContent())) {
            return "";
        }
        String content = template.getContent();
        if (variables == null || variables.isEmpty()) {
            return content;
        }
        Matcher matcher = VAR_PATTERN.matcher(content);
        StringBuilder buffer = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            Object value = variables.get(key);
            String replacement = value == null ? matcher.group(0) : Objects.toString(value, "");
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private void populateUsage(List<ContractTemplateVO> templates) {
        if (templates.isEmpty()) return;
        Map<Long, Long> counts = new HashMap<>();
        for (OaContractTemplateMapper.Usage usage : templateMapper.usageCounts(OaRecordSupport.tenantId(),
                templates.stream().map(ContractTemplateVO::getId).toList())) {
            counts.put(usage.templateId(), usage.usageCount());
        }
        for (ContractTemplateVO template : templates) template.setUsageCount(counts.getOrDefault(template.getId(), 0L));
    }
}
