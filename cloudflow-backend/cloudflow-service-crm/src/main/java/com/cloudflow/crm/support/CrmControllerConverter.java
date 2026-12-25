package com.cloudflow.crm.support;

import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.crm.domain.CrmApproval;
import com.cloudflow.crm.domain.CrmAssignmentRule;
import com.cloudflow.crm.domain.CrmCampaign;
import com.cloudflow.crm.domain.CrmCampaignTargetList;
import com.cloudflow.crm.domain.CrmCompetitor;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmCustomerCredit;
import com.cloudflow.crm.domain.CrmCustomerPoolLog;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.CrmLeadScoreRule;
import com.cloudflow.crm.domain.CrmLostReason;
import com.cloudflow.crm.domain.CrmMassEmail;
import com.cloudflow.crm.domain.CrmMassEmailRecipient;
import com.cloudflow.crm.domain.CrmOpportunity;
import com.cloudflow.crm.domain.CrmOpportunityItem;
import com.cloudflow.crm.domain.CrmOpportunityLostDetail;
import com.cloudflow.crm.domain.CrmOpportunityStageHistory;
import com.cloudflow.crm.domain.CrmPriceBook;
import com.cloudflow.crm.domain.CrmPriceBookEntry;
import com.cloudflow.crm.domain.CrmProduct;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.CrmQuoteLine;
import com.cloudflow.crm.domain.CrmSalesStage;
import com.cloudflow.crm.domain.CrmTargetList;
import com.cloudflow.crm.domain.CrmTargetListMember;
import com.cloudflow.crm.domain.CrmTerritory;
import com.cloudflow.crm.domain.dto.CrmAssignmentRuleQueryDTO;
import com.cloudflow.crm.domain.dto.CrmAssignmentRuleSaveDTO;
import com.cloudflow.crm.domain.dto.CrmCampaignQueryDTO;
import com.cloudflow.crm.domain.dto.CrmCampaignRequest;
import com.cloudflow.crm.domain.dto.CrmCampaignSaveDTO;
import com.cloudflow.crm.domain.dto.CrmCompetitorSaveDTO;
import com.cloudflow.crm.domain.dto.CrmContactQueryDTO;
import com.cloudflow.crm.domain.dto.CrmContactSaveDTO;
import com.cloudflow.crm.domain.dto.CrmCreditSubmitDTO;
import com.cloudflow.crm.domain.dto.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.dto.CrmCustomerSaveDTO;
import com.cloudflow.crm.domain.dto.CrmLeadSaveDTO;
import com.cloudflow.crm.domain.dto.CrmLeadScoreRuleDTO;
import com.cloudflow.crm.domain.dto.CrmLostReasonSaveDTO;
import com.cloudflow.crm.domain.dto.CrmOpportunityQueryDTO;
import com.cloudflow.crm.domain.dto.CrmOpportunitySaveDTO;
import com.cloudflow.crm.domain.dto.CrmPriceBookQueryDTO;
import com.cloudflow.crm.domain.dto.CrmPriceBookSaveDTO;
import com.cloudflow.crm.domain.dto.CrmProductQueryDTO;
import com.cloudflow.crm.domain.dto.CrmProductSaveDTO;
import com.cloudflow.crm.domain.dto.CrmQuoteLineDTO;
import com.cloudflow.crm.domain.dto.CrmQuoteQueryDTO;
import com.cloudflow.crm.domain.dto.CrmQuoteSaveDTO;
import com.cloudflow.crm.domain.dto.CrmTargetListRequest;
import com.cloudflow.crm.domain.dto.CrmTargetListSaveDTO;
import com.cloudflow.crm.domain.dto.CrmTerritoryDTO;
import com.cloudflow.crm.domain.vo.CrmApprovalVO;
import com.cloudflow.crm.domain.vo.CrmAssignmentRuleVO;
import com.cloudflow.crm.domain.vo.CrmCampaignAudienceVO;
import com.cloudflow.crm.domain.vo.CrmCampaignDetailVO;
import com.cloudflow.crm.domain.vo.CrmCampaignTargetListVO;
import com.cloudflow.crm.domain.vo.CrmCampaignVO;
import com.cloudflow.crm.domain.vo.CrmCompetitorVO;
import com.cloudflow.crm.domain.vo.CrmContactVO;
import com.cloudflow.crm.domain.vo.CrmCreditViewVO;
import com.cloudflow.crm.domain.vo.CrmCustomerCreditVO;
import com.cloudflow.crm.domain.vo.CrmCustomerPoolLogVO;
import com.cloudflow.crm.domain.vo.CrmCustomerVO;
import com.cloudflow.crm.domain.vo.CrmLeadScoreRuleVO;
import com.cloudflow.crm.domain.vo.CrmLeadVO;
import com.cloudflow.crm.domain.vo.CrmLostAnalysisReportVO;
import com.cloudflow.crm.domain.vo.CrmLostReasonVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailDetailVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailPolicyVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailPreviewVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailRecipientVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityItemVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityItemsViewVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityLostDetailVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityStageHistoryVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityVO;
import com.cloudflow.crm.domain.vo.CrmPriceBookEntryVO;
import com.cloudflow.crm.domain.vo.CrmPriceBookVO;
import com.cloudflow.crm.domain.vo.CrmProductVO;
import com.cloudflow.crm.domain.vo.CrmProfileReportVO;
import com.cloudflow.crm.domain.vo.CrmQuoteLineVO;
import com.cloudflow.crm.domain.vo.CrmQuoteVO;
import com.cloudflow.crm.domain.vo.CrmSalesStageVO;
import com.cloudflow.crm.domain.vo.CrmTargetListDetailVO;
import com.cloudflow.crm.domain.vo.CrmTargetListMemberVO;
import com.cloudflow.crm.domain.vo.CrmTargetListVO;
import com.cloudflow.crm.domain.vo.CrmTerritoryVO;
import com.cloudflow.crm.service.impl.CrmLostAnalysisService;
import com.cloudflow.crm.service.opportunity.CrmOpportunityItemService;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * CRM 控制器层实体与 DTO/VO 转换辅助工具（确保控制器签名 100% 与 @TableName 实体及弱类型隔离）。
 */
public final class CrmControllerConverter {

    private CrmControllerConverter() {
    }

    public static <E, V> PageResult<V> mapPage(PageResult<E> source, Function<E, V> mapper) {
        if (source == null) {
            return PageResult.empty(1, 20);
        }
        List<V> items = source.getItems() == null
                ? Collections.emptyList()
                : source.getItems().stream().map(mapper).toList();
        return PageResult.of(items, source.getTotal(), source.getPageNum(), source.getPageSize());
    }

    public static <E, V> List<V> mapList(List<E> source, Function<E, V> mapper) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        return source.stream().map(mapper).toList();
    }

    // ==================== LostAnalysis / ProfileReport ====================

    public static CrmLostReasonVO toLostReasonVO(CrmLostReason entity) {
        if (entity == null) {
            return null;
        }
        CrmLostReasonVO vo = new CrmLostReasonVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmLostReason toLostReasonEntity(CrmLostReasonSaveDTO dto) {
        CrmLostReason entity = new CrmLostReason();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmCompetitorVO toCompetitorVO(CrmCompetitor entity) {
        if (entity == null) {
            return null;
        }
        CrmCompetitorVO vo = new CrmCompetitorVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmCompetitor toCompetitorEntity(CrmCompetitorSaveDTO dto) {
        CrmCompetitor entity = new CrmCompetitor();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmOpportunityLostDetailVO toOpportunityLostDetailVO(CrmOpportunityLostDetail entity) {
        if (entity == null) {
            return null;
        }
        CrmOpportunityLostDetailVO vo = new CrmOpportunityLostDetailVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmLostAnalysisReportVO toLostAnalysisReportVO(CrmLostAnalysisService.Report report) {
        CrmLostAnalysisReportVO vo = new CrmLostAnalysisReportVO();
        if (report == null) {
            return vo;
        }
        long totalCount = 0L;
        BigDecimal totalAmount = BigDecimal.ZERO;
        if (report.reasons() != null) {
            for (CrmLostAnalysisService.ReasonTotal row : report.reasons()) {
                totalCount += row.count();
                if (row.amount() != null) {
                    totalAmount = totalAmount.add(row.amount());
                }
            }
        }
        vo.setTotalCount(totalCount);
        vo.setTotalAmount(totalAmount);

        List<CrmLostAnalysisReportVO.ReasonItemVO> reasonItems = new ArrayList<>();
        if (report.reasons() != null) {
            for (CrmLostAnalysisService.ReasonTotal row : report.reasons()) {
                CrmLostAnalysisReportVO.ReasonItemVO item = new CrmLostAnalysisReportVO.ReasonItemVO();
                item.setReasonId(row.reasonId());
                item.setReasonName(row.reasonName());
                item.setCount(row.count());
                item.setAmount(row.amount() == null ? BigDecimal.ZERO : row.amount());
                BigDecimal ratio = totalCount > 0L
                        ? BigDecimal.valueOf(row.count()).multiply(BigDecimal.valueOf(100))
                                .divide(BigDecimal.valueOf(totalCount), 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                item.setRatio(ratio);
                reasonItems.add(item);
            }
        }
        vo.setReasons(reasonItems);
        vo.setByReason(reasonItems);

        List<CrmLostAnalysisReportVO.CompetitorItemVO> competitorItems = new ArrayList<>();
        if (report.competitors() != null) {
            for (CrmLostAnalysisService.CompetitorTotal row : report.competitors()) {
                CrmLostAnalysisReportVO.CompetitorItemVO item = new CrmLostAnalysisReportVO.CompetitorItemVO();
                item.setCompetitorId(row.competitorId());
                item.setCompetitorName(row.competitorName());
                item.setWonCount(row.wonCount());
                item.setLostCount(row.lostCount());
                item.setCount(row.lostCount());
                item.setAmount(BigDecimal.ZERO);
                competitorItems.add(item);
            }
        }
        vo.setCompetitors(competitorItems);
        vo.setByCompetitor(competitorItems);

        List<CrmLostAnalysisReportVO.TrendItemVO> trendItems = new ArrayList<>();
        if (report.trend() != null) {
            for (CrmLostAnalysisService.Trend row : report.trend()) {
                CrmLostAnalysisReportVO.TrendItemVO item = new CrmLostAnalysisReportVO.TrendItemVO();
                item.setMonth(row.month());
                item.setCount(row.count());
                item.setAmount(row.amount() == null ? BigDecimal.ZERO : row.amount());
                trendItems.add(item);
            }
        }
        vo.setTrend(trendItems);
        return vo;
    }

    public static CrmProfileReportVO toProfileReportVO(Map<String, Object> raw) {
        CrmProfileReportVO vo = new CrmProfileReportVO();
        if (raw == null) {
            return vo;
        }
        Object funnelObj = raw.get("funnel");
        if (funnelObj instanceof Map<?, ?> funnelMap) {
            Map<String, Long> funnel = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : funnelMap.entrySet()) {
                if (entry.getKey() != null) {
                    funnel.put(String.valueOf(entry.getKey()), toLong(entry.getValue()));
                }
            }
            vo.setFunnel(funnel);
        }
        Object distObj = raw.get("distribution");
        if (distObj instanceof List<?> distList) {
            List<CrmProfileReportVO.DistributionItemVO> items = new ArrayList<>();
            for (Object element : distList) {
                if (element instanceof Map<?, ?> row) {
                    CrmProfileReportVO.DistributionItemVO item = new CrmProfileReportVO.DistributionItemVO();
                    item.setName(row.get("name") == null ? "" : String.valueOf(row.get("name")));
                    item.setLeads(toLong(row.get("leads")));
                    item.setCustomers(toLong(row.get("customers")));
                    items.add(item);
                }
            }
            vo.setDistribution(items);
        }
        return vo;
    }

    // ==================== Lead / LeadScore / AssignmentRule ====================

    public static CrmLeadVO toLeadVO(CrmLead entity) {
        if (entity == null) {
            return null;
        }
        CrmLeadVO vo = new CrmLeadVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setScore(entity.getLeadScore());
        vo.setEstimatedAmount(entity.getAnnualRevenue());
        return vo;
    }

    public static CrmLead toLeadEntity(CrmLeadSaveDTO dto) {
        CrmLead entity = new CrmLead();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getLeadScore() == null && dto.getScore() != null) {
                entity.setLeadScore(dto.getScore());
            }
            if (entity.getAnnualRevenue() == null && dto.getEstimatedAmount() != null) {
                entity.setAnnualRevenue(dto.getEstimatedAmount());
            }
        }
        return entity;
    }

    public static CrmLeadScoreRuleVO toLeadScoreRuleVO(CrmLeadScoreRule entity) {
        if (entity == null) {
            return null;
        }
        CrmLeadScoreRuleVO vo = new CrmLeadScoreRuleVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setMatchValue(entity.getFieldValue());
        vo.setScoreDelta(entity.getScore());
        return vo;
    }

    public static CrmLeadScoreRule toLeadScoreRuleEntity(CrmLeadScoreRuleDTO dto) {
        CrmLeadScoreRule entity = new CrmLeadScoreRule();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getFieldValue() == null && dto.getMatchValue() != null) {
                entity.setFieldValue(dto.getMatchValue());
            }
            if (entity.getScore() == null && dto.getScoreDelta() != null) {
                entity.setScore(dto.getScoreDelta());
            }
        }
        return entity;
    }

    public static CrmAssignmentRuleVO toAssignmentRuleVO(CrmAssignmentRule entity) {
        if (entity == null) {
            return null;
        }
        CrmAssignmentRuleVO vo = new CrmAssignmentRuleVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setTargetType(entity.getRuleType());
        vo.setMatchSource(entity.getSource());
        vo.setMatchIndustry(entity.getIndustry());
        vo.setAssignMode(entity.getAssignStrategy());
        vo.setAssigneeUserIds(entity.getCandidateUserIds());
        vo.setEnabledFlag("ACTIVE".equalsIgnoreCase(entity.getStatus()) ? 1 : 0);
        return vo;
    }

    public static CrmAssignmentRule toAssignmentRuleQueryEntity(CrmAssignmentRuleQueryDTO dto) {
        CrmAssignmentRule entity = new CrmAssignmentRule();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getRuleType() == null && dto.getTargetType() != null) {
                entity.setRuleType(dto.getTargetType());
            }
        }
        return entity;
    }

    public static CrmAssignmentRule toAssignmentRuleEntity(CrmAssignmentRuleSaveDTO dto) {
        CrmAssignmentRule entity = new CrmAssignmentRule();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getRuleType() == null && dto.getTargetType() != null) {
                entity.setRuleType(dto.getTargetType());
            }
            if (entity.getSource() == null && dto.getMatchSource() != null) {
                entity.setSource(dto.getMatchSource());
            }
            if (entity.getIndustry() == null && dto.getMatchIndustry() != null) {
                entity.setIndustry(dto.getMatchIndustry());
            }
            if (entity.getAssignStrategy() == null && dto.getAssignMode() != null) {
                entity.setAssignStrategy(dto.getAssignMode());
            }
            if (entity.getCandidateUserIds() == null && dto.getAssigneeUserIds() != null) {
                entity.setCandidateUserIds(dto.getAssigneeUserIds());
            }
            if (entity.getStatus() == null && dto.getEnabledFlag() != null) {
                entity.setStatus(Integer.valueOf(1).equals(dto.getEnabledFlag()) ? "ACTIVE" : "INACTIVE");
            }
        }
        return entity;
    }

    // ==================== Campaign / TargetList / MassEmail ====================

    public static CrmCampaignVO toCampaignVO(CrmCampaign entity) {
        if (entity == null) {
            return null;
        }
        CrmCampaignVO vo = new CrmCampaignVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setCampaignNo(entity.getCampaignCode());
        vo.setBudgetAmount(entity.getBudget());
        vo.setExpectedRevenue(entity.getRevenue());
        vo.setRemark(entity.getDescription());
        return vo;
    }

    public static CrmCampaign toCampaignQueryEntity(CrmCampaignQueryDTO dto) {
        CrmCampaign entity = new CrmCampaign();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmCampaignRequest toCampaignRequest(CrmCampaignSaveDTO dto) {
        CrmCampaignRequest request = new CrmCampaignRequest();
        if (dto == null) {
            return request;
        }
        CrmCampaign campaign = new CrmCampaign();
        if (dto.getCampaign() != null) {
            CrmCampaignSaveDTO.CampaignItemDTO item = dto.getCampaign();
            BeanUtils.copyProperties(item, campaign);
            if (campaign.getCampaignCode() == null && item.getCampaignNo() != null) {
                campaign.setCampaignCode(item.getCampaignNo());
            }
            if (campaign.getBudget() == null && item.getBudgetAmount() != null) {
                campaign.setBudget(item.getBudgetAmount());
            }
            if (campaign.getRevenue() == null && item.getExpectedRevenue() != null) {
                campaign.setRevenue(item.getExpectedRevenue());
            }
            if (campaign.getDescription() == null && item.getRemark() != null) {
                campaign.setDescription(item.getRemark());
            }
        } else {
            BeanUtils.copyProperties(dto, campaign);
            if (campaign.getCampaignCode() == null && dto.getCampaignNo() != null) {
                campaign.setCampaignCode(dto.getCampaignNo());
            }
            if (campaign.getBudget() == null && dto.getBudgetAmount() != null) {
                campaign.setBudget(dto.getBudgetAmount());
            }
            if (campaign.getRevenue() == null && dto.getExpectedRevenue() != null) {
                campaign.setRevenue(dto.getExpectedRevenue());
            }
            if (campaign.getDescription() == null && dto.getRemark() != null) {
                campaign.setDescription(dto.getRemark());
            }
        }
        request.setCampaign(campaign);
        if (dto.getTargetLists() != null) {
            List<CrmCampaignTargetList> relations = new ArrayList<>();
            for (CrmCampaignSaveDTO.TargetListLinkDTO link : dto.getTargetLists()) {
                CrmCampaignTargetList relation = new CrmCampaignTargetList();
                BeanUtils.copyProperties(link, relation);
                relations.add(relation);
            }
            request.setTargetLists(relations);
        }
        return request;
    }

    public static CrmCampaignTargetListVO toCampaignTargetListVO(CrmCampaignTargetList entity) {
        if (entity == null) {
            return null;
        }
        CrmCampaignTargetListVO vo = new CrmCampaignTargetListVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmCampaignDetailVO toCampaignDetailVO(Map<String, Object> raw) {
        CrmCampaignDetailVO vo = new CrmCampaignDetailVO();
        if (raw == null) {
            return vo;
        }
        Object campaignObj = raw.get("campaign");
        if (campaignObj instanceof CrmCampaign campaign) {
            vo.setCampaign(toCampaignVO(campaign));
        }
        Object listsObj = raw.get("targetLists");
        if (listsObj instanceof List<?> listItems) {
            List<CrmCampaignTargetListVO> targetLists = new ArrayList<>();
            for (Object item : listItems) {
                if (item instanceof CrmCampaignTargetList relation) {
                    targetLists.add(toCampaignTargetListVO(relation));
                }
            }
            vo.setTargetLists(targetLists);
        }
        return vo;
    }

    public static CrmCampaignAudienceVO toCampaignAudienceVO(Map<String, Object> raw) {
        CrmCampaignAudienceVO vo = new CrmCampaignAudienceVO();
        if (raw == null) {
            return vo;
        }
        vo.setIncludedCount(toInteger(raw.get("includedCount")));
        vo.setExcludedCount(toInteger(raw.get("excludedCount")));
        vo.setOptedOutCount(toInteger(raw.get("optedOutCount")));
        vo.setInvalidEmailCount(toInteger(raw.get("invalidEmailCount")));
        vo.setDuplicateCount(toInteger(raw.get("duplicateCount")));
        vo.setRecipientCount(toInteger(raw.get("recipientCount")));
        vo.setSampleLimit(toInteger(raw.get("sampleLimit")));
        vo.setMembers(extractMemberVOs(raw.get("members")));
        return vo;
    }

    public static CrmTargetListVO toTargetListVO(CrmTargetList entity) {
        if (entity == null) {
            return null;
        }
        CrmTargetListVO vo = new CrmTargetListVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmTargetListMemberVO toTargetListMemberVO(CrmTargetListMember entity) {
        if (entity == null) {
            return null;
        }
        CrmTargetListMemberVO vo = new CrmTargetListMemberVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmTargetListDetailVO toTargetListDetailVO(Map<String, Object> raw) {
        CrmTargetListDetailVO vo = new CrmTargetListDetailVO();
        if (raw == null) {
            return vo;
        }
        Object listObj = raw.get("list");
        if (listObj instanceof CrmTargetList list) {
            vo.setList(toTargetListVO(list));
        }
        vo.setMembers(extractMemberVOs(raw.get("members")));
        vo.setVisibleMemberCount(toInteger(raw.get("visibleMemberCount")));
        return vo;
    }

    public static CrmTargetListRequest toTargetListRequest(CrmTargetListSaveDTO dto) {
        CrmTargetListRequest request = new CrmTargetListRequest();
        if (dto == null) {
            return request;
        }
        if (dto.getList() != null) {
            CrmTargetList list = new CrmTargetList();
            BeanUtils.copyProperties(dto.getList(), list);
            request.setList(list);
        }
        request.setCondition(dto.getCondition());
        if (dto.getMembers() != null) {
            List<CrmTargetListMember> members = new ArrayList<>();
            for (CrmTargetListSaveDTO.TargetListMemberDTO item : dto.getMembers()) {
                CrmTargetListMember member = new CrmTargetListMember();
                BeanUtils.copyProperties(item, member);
                members.add(member);
            }
            request.setMembers(members);
        }
        return request;
    }

    public static CrmMassEmailVO toMassEmailVO(CrmMassEmail entity) {
        if (entity == null) {
            return null;
        }
        CrmMassEmailVO vo = new CrmMassEmailVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmMassEmailRecipientVO toMassEmailRecipientVO(CrmMassEmailRecipient entity) {
        if (entity == null) {
            return null;
        }
        CrmMassEmailRecipientVO vo = new CrmMassEmailRecipientVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmMassEmailDetailVO toMassEmailDetailVO(Map<String, Object> raw) {
        CrmMassEmailDetailVO vo = new CrmMassEmailDetailVO();
        if (raw == null) {
            return vo;
        }
        Object taskObj = raw.get("task");
        if (taskObj instanceof CrmMassEmail task) {
            vo.setTask(toMassEmailVO(task));
        }
        Object recipientsObj = raw.get("recipients");
        if (recipientsObj instanceof PageResult<?> page) {
            List<CrmMassEmailRecipientVO> items = new ArrayList<>();
            if (page.getItems() != null) {
                for (Object item : page.getItems()) {
                    if (item instanceof CrmMassEmailRecipient recipient) {
                        items.add(toMassEmailRecipientVO(recipient));
                    }
                }
            }
            vo.setRecipients(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
        }
        vo.setPolicy(toMassEmailPolicyVO(raw.get("policy")));
        return vo;
    }

    public static CrmMassEmailPreviewVO toMassEmailPreviewVO(Map<String, Object> raw) {
        CrmMassEmailPreviewVO vo = new CrmMassEmailPreviewVO();
        if (raw == null) {
            return vo;
        }
        vo.setIncludedCount(toInteger(raw.get("includedCount")));
        vo.setExcludedCount(toInteger(raw.get("excludedCount")));
        vo.setOptedOutCount(toInteger(raw.get("optedOutCount")));
        vo.setInvalidEmailCount(toInteger(raw.get("invalidEmailCount")));
        vo.setDuplicateCount(toInteger(raw.get("duplicateCount")));
        vo.setRecipientCount(toInteger(raw.get("recipientCount")));
        vo.setSampleLimit(toInteger(raw.get("sampleLimit")));
        vo.setMembers(extractMemberVOs(raw.get("members")));
        vo.setMassEmailId(toNullableLong(raw.get("massEmailId")));
        vo.setVersion(toInteger(raw.get("version")));
        vo.setPreviewDigest(toNullableString(raw.get("previewDigest")));
        vo.setConfirmationThreshold(toInteger(raw.get("confirmationThreshold")));
        vo.setRequiresConfirmation(toNullableBoolean(raw.get("requiresConfirmation")));
        vo.setReady(toNullableBoolean(raw.get("ready")));
        vo.setReason(toNullableString(raw.get("reason")));
        vo.setPreviewHtml(toNullableString(raw.get("previewHtml")));
        vo.setPolicy(toMassEmailPolicyVO(raw.get("policy")));
        return vo;
    }

    // ==================== Customer / Pool / Credit / Territory ====================

    public static CrmCustomerVO toCustomerVO(CrmCustomer entity) {
        if (entity == null) {
            return null;
        }
        CrmCustomerVO vo = new CrmCustomerVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmCustomer toCustomerQueryEntity(CrmCustomerQueryDTO dto) {
        CrmCustomer entity = new CrmCustomer();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmCustomer toCustomerEntity(CrmCustomerSaveDTO dto) {
        CrmCustomer entity = new CrmCustomer();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmCustomerPoolLogVO toCustomerPoolLogVO(CrmCustomerPoolLog entity) {
        if (entity == null) {
            return null;
        }
        CrmCustomerPoolLogVO vo = new CrmCustomerPoolLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmCustomerCreditVO toCustomerCreditVO(CrmCustomerCredit entity) {
        if (entity == null) {
            return null;
        }
        CrmCustomerCreditVO vo = new CrmCustomerCreditVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmCustomerCredit toCustomerCreditEntity(CrmCreditSubmitDTO dto) {
        CrmCustomerCredit entity = new CrmCustomerCredit();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmCreditViewVO toCreditViewVO(Map<String, Object> raw) {
        CrmCreditViewVO vo = new CrmCreditViewVO();
        if (raw == null) {
            return vo;
        }
        Object creditObj = raw.get("credit");
        if (creditObj instanceof CrmCustomerCredit credit) {
            vo.setCredit(toCustomerCreditVO(credit));
        }
        vo.setOccupied(toNullableBigDecimal(raw.get("occupied")));
        vo.setOverdue(toNullableBigDecimal(raw.get("overdue")));
        vo.setAvailable(toNullableBigDecimal(raw.get("available")));
        vo.setEffective(toNullableBoolean(raw.get("effective")));
        vo.setBypassActive(toNullableBoolean(raw.get("bypassActive")));
        Object approvalObj = raw.get("pendingApproval");
        if (approvalObj instanceof CrmApproval approval) {
            CrmApprovalVO approvalVO = new CrmApprovalVO();
            BeanUtils.copyProperties(approval, approvalVO);
            vo.setPendingApproval(approvalVO);
        }
        return vo;
    }

    public static CrmTerritoryVO toTerritoryVO(CrmTerritory entity) {
        if (entity == null) {
            return null;
        }
        CrmTerritoryVO vo = new CrmTerritoryVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmTerritory toTerritoryEntity(CrmTerritoryDTO dto) {
        CrmTerritory entity = new CrmTerritory();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    // ==================== Contact ====================

    public static CrmContactVO toContactVO(CrmContact entity) {
        if (entity == null) {
            return null;
        }
        CrmContactVO vo = new CrmContactVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmContact toContactQueryEntity(CrmContactQueryDTO dto) {
        CrmContact entity = new CrmContact();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmContact toContactEntity(CrmContactSaveDTO dto) {
        CrmContact entity = new CrmContact();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    // ==================== Opportunity / SalesStage / Items / History ====================

    public static CrmOpportunityVO toOpportunityVO(CrmOpportunity entity) {
        if (entity == null) {
            return null;
        }
        CrmOpportunityVO vo = new CrmOpportunityVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmOpportunity toOpportunityQueryEntity(CrmOpportunityQueryDTO dto) {
        CrmOpportunity entity = new CrmOpportunity();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmOpportunity toOpportunityEntity(CrmOpportunitySaveDTO dto) {
        CrmOpportunity entity = new CrmOpportunity();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmSalesStageVO toSalesStageVO(CrmSalesStage entity) {
        if (entity == null) {
            return null;
        }
        CrmSalesStageVO vo = new CrmSalesStageVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmOpportunityStageHistoryVO toOpportunityStageHistoryVO(CrmOpportunityStageHistory entity) {
        if (entity == null) {
            return null;
        }
        CrmOpportunityStageHistoryVO vo = new CrmOpportunityStageHistoryVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmOpportunityItemVO toOpportunityItemVO(CrmOpportunityItem entity) {
        if (entity == null) {
            return null;
        }
        CrmOpportunityItemVO vo = new CrmOpportunityItemVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setProductCode(entity.getProductNo());
        return vo;
    }

    public static CrmOpportunityItemsViewVO toOpportunityItemsViewVO(CrmOpportunityItemService.View view) {
        if (view == null) {
            return null;
        }
        CrmOpportunityItemsViewVO vo = new CrmOpportunityItemsViewVO();
        vo.setOpportunityId(view.opportunityId());
        vo.setVersion(view.version());
        vo.setItems(mapList(view.items(), CrmControllerConverter::toOpportunityItemVO));
        vo.setSubtotal(view.subtotal());
        vo.setTaxAmount(view.taxAmount());
        vo.setTotalAmount(view.totalAmount());
        vo.setExpectedAmount(view.expectedAmount());
        vo.setWeightedAmount(view.weightedAmount());
        return vo;
    }

    // ==================== Quote / QuoteLine ====================

    public static CrmQuoteLineVO toQuoteLineVO(CrmQuoteLine entity) {
        if (entity == null) {
            return null;
        }
        CrmQuoteLineVO vo = new CrmQuoteLineVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setLineId(entity.getQuoteLineId());
        vo.setProductCode(entity.getProductNo());
        return vo;
    }

    public static CrmQuoteLine toQuoteLineEntity(CrmQuoteLineDTO dto) {
        CrmQuoteLine entity = new CrmQuoteLine();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getQuoteLineId() == null && dto.getLineId() != null) {
                entity.setQuoteLineId(dto.getLineId());
            }
            if (entity.getProductNo() == null && dto.getProductCode() != null) {
                entity.setProductNo(dto.getProductCode());
            }
        }
        return entity;
    }

    public static CrmQuoteVO toQuoteVO(CrmQuote entity) {
        if (entity == null) {
            return null;
        }
        CrmQuoteVO vo = new CrmQuoteVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    public static CrmQuote toQuoteQueryEntity(CrmQuoteQueryDTO dto) {
        CrmQuote entity = new CrmQuote();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    public static CrmQuote toQuoteEntity(CrmQuoteSaveDTO dto) {
        CrmQuote entity = new CrmQuote();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity, "quoteLines", "lines");
        }
        return entity;
    }

    public static List<CrmQuoteLine> toQuoteLineEntities(CrmQuoteSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        List<CrmQuoteLineDTO> sourceLines = dto.getQuoteLines() != null ? dto.getQuoteLines() : dto.getLines();
        if (sourceLines == null) {
            return null;
        }
        return mapList(sourceLines, CrmControllerConverter::toQuoteLineEntity);
    }

    // ==================== Product / PriceBook / PriceBookEntry ====================

    public static CrmProductVO toProductVO(CrmProduct entity) {
        if (entity == null) {
            return null;
        }
        CrmProductVO vo = new CrmProductVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setProductCode(entity.getProductNo());
        vo.setDescription(entity.getRemark());
        return vo;
    }

    public static CrmProduct toProductQueryEntity(CrmProductQueryDTO dto) {
        CrmProduct entity = new CrmProduct();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getProductNo() == null && dto.getProductCode() != null) {
                entity.setProductNo(dto.getProductCode());
            }
        }
        return entity;
    }

    public static CrmProduct toProductEntity(CrmProductSaveDTO dto) {
        CrmProduct entity = new CrmProduct();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getProductNo() == null && dto.getProductCode() != null) {
                entity.setProductNo(dto.getProductCode());
            }
            if (entity.getRemark() == null && dto.getDescription() != null) {
                entity.setRemark(dto.getDescription());
            }
        }
        return entity;
    }

    public static CrmPriceBookVO toPriceBookVO(CrmPriceBook entity) {
        if (entity == null) {
            return null;
        }
        CrmPriceBookVO vo = new CrmPriceBookVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setBookCode(entity.getPriceBookNo());
        vo.setBookName(entity.getPriceBookName());
        vo.setEffectiveStart(entity.getStartDate());
        vo.setEffectiveEnd(entity.getEndDate());
        return vo;
    }

    public static CrmPriceBook toPriceBookQueryEntity(CrmPriceBookQueryDTO dto) {
        CrmPriceBook entity = new CrmPriceBook();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getPriceBookName() == null && dto.getBookName() != null) {
                entity.setPriceBookName(dto.getBookName());
            }
            if (entity.getPriceBookNo() == null && dto.getBookCode() != null) {
                entity.setPriceBookNo(dto.getBookCode());
            }
        }
        return entity;
    }

    public static CrmPriceBook toPriceBookEntity(CrmPriceBookSaveDTO dto) {
        CrmPriceBook entity = new CrmPriceBook();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
            if (entity.getPriceBookNo() == null && dto.getBookCode() != null) {
                entity.setPriceBookNo(dto.getBookCode());
            }
            if (entity.getPriceBookName() == null && dto.getBookName() != null) {
                entity.setPriceBookName(dto.getBookName());
            }
            if (entity.getStartDate() == null && dto.getEffectiveStart() != null) {
                entity.setStartDate(dto.getEffectiveStart());
            }
            if (entity.getEndDate() == null && dto.getEffectiveEnd() != null) {
                entity.setEndDate(dto.getEffectiveEnd());
            }
        }
        return entity;
    }

    public static CrmPriceBookEntryVO toPriceBookEntryVO(CrmPriceBookEntry entity) {
        if (entity == null) {
            return null;
        }
        CrmPriceBookEntryVO vo = new CrmPriceBookEntryVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setProductCode(entity.getProductNo());
        return vo;
    }

    // ==================== Private helpers ====================

    private static List<CrmTargetListMemberVO> extractMemberVOs(Object rawMembers) {
        List<CrmTargetListMemberVO> result = new ArrayList<>();
        if (rawMembers instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof CrmTargetListMember member) {
                    result.add(toTargetListMemberVO(member));
                }
            }
        }
        return result;
    }

    private static CrmMassEmailPolicyVO toMassEmailPolicyVO(Object rawPolicy) {
        if (!(rawPolicy instanceof Map<?, ?> policyMap)) {
            return null;
        }
        CrmMassEmailPolicyVO policy = new CrmMassEmailPolicyVO();
        policy.setSendingEnabled(toNullableBoolean(policyMap.get("sendingEnabled")));
        policy.setTrackingEnabled(toNullableBoolean(policyMap.get("trackingEnabled")));
        policy.setPublicOrigin(toNullableString(policyMap.get("publicOrigin")));
        policy.setConfirmationThreshold(toInteger(policyMap.get("confirmationThreshold")));
        policy.setReason(toNullableString(policyMap.get("reason")));
        Object hostsObj = policyMap.get("allowedHosts");
        if (hostsObj instanceof List<?> hosts) {
            List<String> allowedHosts = new ArrayList<>();
            for (Object host : hosts) {
                if (host != null) {
                    allowedHosts.add(String.valueOf(host));
                }
            }
            policy.setAllowedHosts(allowedHosts);
        }
        return policy;
    }

    private static long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return 0L;
    }

    private static Long toNullableLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    private static Integer toInteger(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return null;
    }

    private static Boolean toNullableBoolean(Object value) {
        if (value instanceof Boolean flag) {
            return flag;
        }
        return null;
    }

    private static String toNullableString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static BigDecimal toNullableBigDecimal(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return null;
    }
}
