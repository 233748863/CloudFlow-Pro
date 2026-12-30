package com.cloudflow.auth.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.auth.domain.BusinessRule;
import com.cloudflow.auth.domain.BusinessRuleHitRecord;
import com.cloudflow.auth.domain.BusinessRuleVersion;
import com.cloudflow.auth.domain.dto.BusinessRuleHitRecordCreateDTO;
import com.cloudflow.auth.domain.dto.RuleEvaluateRequestDTO;
import com.cloudflow.auth.domain.vo.BusinessRuleHitRecordVO;
import com.cloudflow.auth.domain.vo.BusinessRuleVO;
import com.cloudflow.auth.domain.vo.BusinessRuleVersionVO;
import com.cloudflow.auth.domain.vo.PublishedRuleVO;
import com.cloudflow.auth.domain.vo.RuleEvaluateResultVO;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;

import java.util.List;

/**
 * 业务规则服务。
 */
public interface IBusinessRuleService extends IService<BusinessRule> {

    PageResult<BusinessRuleVO> selectRulePage(String module, String ruleCode, Integer enabled, PageQuery pageQuery);

    BusinessRuleVO selectRuleVOById(Long id);

    BusinessRuleVO getEffectiveRuleVO(String ruleCode, String module);

    PageResult<BusinessRuleVersionVO> selectVersionPage(Long ruleId, String ruleCode, String status, PageQuery pageQuery);

    PageResult<BusinessRuleHitRecordVO> selectHitRecordPage(String ruleCode, String businessType, String hitResult, boolean deduplicate, PageQuery pageQuery);

    BusinessRuleVersionVO createDraftVO(BusinessRule rule);

    BusinessRuleVersionVO createDraftVO(BusinessRule rule, String conditionExpression);

    RuleEvaluateResultVO evaluateRule(RuleEvaluateRequestDTO request);

    List<PublishedRuleVO> getPublishedHrAdvancePolicy(boolean payrollDeduction);

    void recordInnerHit(BusinessRuleHitRecordCreateDTO dto);

    Page<BusinessRule> queryPage(String module, String ruleCode, Integer enabled, Integer pageNum, Integer pageSize);

    BusinessRule getEffectiveRule(String ruleCode);

    boolean createRule(BusinessRule rule);

    boolean createRule(BusinessRule rule, String conditionExpression);

    boolean updateRule(BusinessRule rule);

    boolean setEnabled(Long id, Integer enabled);

    BusinessRuleVersion createDraft(BusinessRule rule);

    BusinessRuleVersion createDraft(BusinessRule rule, String conditionExpression);

    boolean publishVersion(Long versionId);

    boolean rollbackToVersion(Long ruleId, Long versionId);

    Page<BusinessRuleVersion> queryVersions(Long ruleId, String ruleCode, String status, Integer pageNum, Integer pageSize);

    Page<BusinessRuleHitRecord> queryHitRecords(String ruleCode, String businessType, String hitResult, Integer pageNum, Integer pageSize);

    Page<BusinessRuleHitRecord> queryHitRecords(String ruleCode, String businessType, String hitResult, Integer pageNum, Integer pageSize, boolean deduplicate);

    boolean recordHit(BusinessRuleHitRecord record);
}
