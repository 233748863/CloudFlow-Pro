package com.cloudflow.crm.service.impl;

import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.dto.CrmDuplicateCheckRequest;
import com.cloudflow.crm.domain.vo.CrmDuplicateCheckResultVO;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmLeadMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 线索与客户智能查重服务（支持统一社会信用代码、手机号、邮箱精确查重，以及企业简称归一化模糊查重）。
 */
@Service
@RequiredArgsConstructor
public class CrmDuplicateCheckService {

    private final CrmCustomerMapper customerMapper;
    private final CrmLeadMapper leadMapper;

    public CrmDuplicateCheckResultVO check(CrmDuplicateCheckRequest request) {
        CrmDuplicateCheckResultVO result = new CrmDuplicateCheckResultVO();
        if (request == null) {
            return result;
        }
        Long tenantId = CrmRecordSupport.tenantId();
        String rawName = StringUtils.hasText(request.getCompanyName()) ? request.getCompanyName() : request.getName();
        String normName = normalizeCompanyName(rawName);
        String normPhone = normalizePhone(StringUtils.hasText(request.getMobile()) ? request.getMobile() : request.getPhone());
        String normAltPhone = normalizePhone(request.getPhone());
        String normEmail = normalizeEmail(request.getEmail());
        String normCreditCode = normalizeCreditCode(request.getCreditCode());

        if (!StringUtils.hasText(normName) && !StringUtils.hasText(normPhone)
                && !StringUtils.hasText(normEmail) && !StringUtils.hasText(normCreditCode)) {
            return result;
        }

        String nameKeyword = normName.length() >= 2 ? normName.substring(0, Math.min(normName.length(), 8)) : null;

        List<CrmCustomer> customerCandidates = customerMapper.selectDuplicateCandidates(
                tenantId, nameKeyword, normPhone, normEmail, normCreditCode, request.getExcludeId());
        if (customerCandidates != null) {
            for (CrmCustomer candidate : customerCandidates) {
                CrmDuplicateCheckResultVO.DuplicateMatchItem item = matchCustomer(
                        candidate, normName, normPhone, normAltPhone, normEmail, normCreditCode);
                if (item != null) {
                    result.getCustomerMatches().add(item);
                    if ("EXACT".equals(item.getMatchType())) {
                        result.setHasExactDuplicate(true);
                    } else {
                        result.setHasFuzzyDuplicate(true);
                    }
                }
            }
        }

        List<CrmLead> leadCandidates = leadMapper.selectDuplicateCandidates(
                tenantId, nameKeyword, normPhone, normEmail, request.getExcludeId());
        if (leadCandidates != null) {
            for (CrmLead candidate : leadCandidates) {
                CrmDuplicateCheckResultVO.DuplicateMatchItem item = matchLead(
                        candidate, normName, normPhone, normAltPhone, normEmail);
                if (item != null) {
                    result.getLeadMatches().add(item);
                    if ("EXACT".equals(item.getMatchType())) {
                        result.setHasExactDuplicate(true);
                    } else {
                        result.setHasFuzzyDuplicate(true);
                    }
                }
            }
        }

        return result;
    }

    private CrmDuplicateCheckResultVO.DuplicateMatchItem matchCustomer(CrmCustomer candidate,
                                                                       String normName,
                                                                       String normPhone,
                                                                       String normAltPhone,
                                                                       String normEmail,
                                                                       String normCreditCode) {
        List<String> exactFields = new ArrayList<>();
        List<String> fuzzyFields = new ArrayList<>();

        if (StringUtils.hasText(normCreditCode) && normCreditCode.equals(normalizeCreditCode(candidate.getCreditCode()))) {
            exactFields.add("creditCode");
        }
        String candPhone = normalizePhone(candidate.getPhone());
        if (StringUtils.hasText(candPhone) && (candPhone.equals(normPhone) || candPhone.equals(normAltPhone))) {
            exactFields.add("phone");
        }
        if (StringUtils.hasText(normEmail) && normEmail.equals(normalizeEmail(candidate.getEmail()))) {
            exactFields.add("email");
        }
        String candName = normalizeCompanyName(candidate.getCustomerName());
        if (StringUtils.hasText(normName) && StringUtils.hasText(candName)) {
            if (normName.equals(candName)) {
                exactFields.add("customerName");
            } else if (isFuzzyNameMatch(normName, candName)) {
                fuzzyFields.add("customerName");
            }
        }

        if (exactFields.isEmpty() && fuzzyFields.isEmpty()) {
            return null;
        }
        CrmDuplicateCheckResultVO.DuplicateMatchItem item = new CrmDuplicateCheckResultVO.DuplicateMatchItem();
        item.setEntityType("CUSTOMER");
        item.setId(candidate.getCustomerId());
        item.setCode(candidate.getCustomerCode());
        item.setName(candidate.getCustomerName());
        item.setOwnerName(candidate.getOwnerName());
        if (!exactFields.isEmpty()) {
            item.setMatchType("EXACT");
            item.setMatchedFields(exactFields);
        } else {
            item.setMatchType("FUZZY");
            item.setMatchedFields(fuzzyFields);
        }
        return item;
    }

    private CrmDuplicateCheckResultVO.DuplicateMatchItem matchLead(CrmLead candidate,
                                                                   String normName,
                                                                   String normPhone,
                                                                   String normAltPhone,
                                                                   String normEmail) {
        List<String> exactFields = new ArrayList<>();
        List<String> fuzzyFields = new ArrayList<>();

        String candMobile = normalizePhone(candidate.getMobile());
        String candPhone = normalizePhone(candidate.getPhone());
        if (StringUtils.hasText(normPhone) && (normPhone.equals(candMobile) || normPhone.equals(candPhone))) {
            exactFields.add("mobile");
        } else if (StringUtils.hasText(normAltPhone) && (normAltPhone.equals(candMobile) || normAltPhone.equals(candPhone))) {
            exactFields.add("phone");
        }
        if (StringUtils.hasText(normEmail) && normEmail.equals(normalizeEmail(candidate.getEmail()))) {
            exactFields.add("email");
        }
        String candName = normalizeCompanyName(
                StringUtils.hasText(candidate.getCompanyName()) ? candidate.getCompanyName() : candidate.getLeadName());
        if (StringUtils.hasText(normName) && StringUtils.hasText(candName)) {
            if (normName.equals(candName)) {
                exactFields.add("companyName");
            } else if (isFuzzyNameMatch(normName, candName)) {
                fuzzyFields.add("companyName");
            }
        }

        if (exactFields.isEmpty() && fuzzyFields.isEmpty()) {
            return null;
        }
        CrmDuplicateCheckResultVO.DuplicateMatchItem item = new CrmDuplicateCheckResultVO.DuplicateMatchItem();
        item.setEntityType("LEAD");
        item.setId(candidate.getLeadId());
        item.setCode(candidate.getLeadNo());
        item.setName(StringUtils.hasText(candidate.getCompanyName()) ? candidate.getCompanyName() : candidate.getLeadName());
        item.setOwnerName(candidate.getOwnerName());
        if (!exactFields.isEmpty()) {
            item.setMatchType("EXACT");
            item.setMatchedFields(exactFields);
        } else {
            item.setMatchType("FUZZY");
            item.setMatchedFields(fuzzyFields);
        }
        return item;
    }

    public static String normalizeCompanyName(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        String cleaned = raw.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[\\s\\p{Punct}（）()【】\\[\\]·—\\-]", "");
        String[] suffixes = {
                "股份有限公司", "有限责任公司", "集团有限公司", "科技有限公司", "信息技术有限公司",
                "有限公司", "集团", "公司", "inc", "ltd", "corp", "llc", "co"
        };
        for (String suffix : suffixes) {
            if (cleaned.length() > suffix.length() + 1 && cleaned.endsWith(suffix)) {
                cleaned = cleaned.substring(0, cleaned.length() - suffix.length());
            }
        }
        return cleaned;
    }

    public static boolean isFuzzyNameMatch(String left, String right) {
        if (!StringUtils.hasText(left) || !StringUtils.hasText(right)) {
            return false;
        }
        int minLen = Math.min(left.length(), right.length());
        if (minLen < 3) {
            return false;
        }
        return left.contains(right) || right.contains(left);
    }

    public static String normalizePhone(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        return raw.replaceAll("[^0-9]", "");
    }

    public static String normalizeEmail(String raw) {
        return StringUtils.hasText(raw) ? raw.trim().toLowerCase(Locale.ROOT) : "";
    }

    public static String normalizeCreditCode(String raw) {
        return StringUtils.hasText(raw) ? raw.trim().toUpperCase(Locale.ROOT) : "";
    }
}
