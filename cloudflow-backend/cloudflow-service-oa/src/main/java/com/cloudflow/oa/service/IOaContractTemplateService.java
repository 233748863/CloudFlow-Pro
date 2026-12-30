package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaContractTemplate;
import com.cloudflow.oa.domain.dto.ContractTemplateRenderRequest;
import com.cloudflow.oa.domain.vo.ContractTemplateVO;

import java.util.List;
import java.util.Map;

/**
 * OA-P0-2 合同模板管理。
 */
public interface IOaContractTemplateService {

    /** 分页列表 (status: ACTIVE/INACTIVE 可选)。 */
    Page<ContractTemplateVO> page(String keyword, String category, String status,
                                  Integer pageNum, Integer pageSize);

    /** 启用中的模板下拉(供新建合同使用)。 */
    List<ContractTemplateVO> listActive(String category);

    ContractTemplateVO getById(Long id);

    boolean save(OaContractTemplate template);

    boolean update(OaContractTemplate template);

    boolean remove(Long id);

    /**
     * 按模板正文进行 {{var}} 占位变量替换，返回最终合同正文。
     * variables 为变量值映射, 缺失的变量保留原占位。
     */
    String renderContent(Long id, Map<String, Object> variables);

    default String renderContent(Long id, ContractTemplateRenderRequest request) {
        return renderContent(id, request == null ? null : request.toVariablesMap());
    }
}
