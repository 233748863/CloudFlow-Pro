package com.cloudflow.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.crm.config.CrmEventStreamConstants;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.dto.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.CrmOpportunity;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.domain.CrmRenewal;
import com.cloudflow.crm.domain.CrmServiceTicket;
import com.cloudflow.crm.domain.vo.HrEmployeeSummaryVO;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmOpportunityMapper;
import com.cloudflow.crm.mapper.CrmQuoteMapper;
import com.cloudflow.crm.mapper.CrmReceivableMapper;
import com.cloudflow.crm.mapper.CrmRenewalMapper;
import com.cloudflow.crm.mapper.CrmServiceTicketMapper;
import com.cloudflow.crm.service.CrmEventPublisher;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.remote.RemoteHrService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 客户域服务。仅负责 CrmCustomer 的 CRUD 与健康度刷新。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmCustomerServiceImpl extends CrmServiceSupport<CrmCustomerMapper, CrmCustomer>
        implements ICrmCustomerService {

    private final CrmActivityMapper activityMapper;
    private final CrmOpportunityMapper opportunityMapper;
    private final CrmQuoteMapper quoteMapper;
    private final CrmRenewalMapper renewalMapper;
    private final CrmReceivableMapper receivableMapper;
    private final CrmServiceTicketMapper serviceTicketMapper;
    private final RemoteHrService remoteHrService;
    private final CrmEventPublisher crmEventPublisher;
    private final CrmProfileService profiles;
    private final CrmAuditTrail audit;
    private final CrmCustomerHealthService healthService;

    @Override
    public PageResult<CrmCustomer> queryPage(CrmCustomerQueryDTO query, PageQuery pageQuery) {
        Page<CrmCustomer> page = baseMapper.selectPageByDataScope(
                pageQuery.build(),
                query,
                DataScopeUtils.listScope("dept_id", "owner_id"));
        return PageResult.build(page);
    }

    @Override
    public CrmCustomer getAccessibleCustomer(Long customerId) {
        if (customerId == null) {
            throw new IllegalArgumentException("客户ID不能为空");
        }
        CrmCustomer customer = baseMapper.selectByIdWithDataScope(
                customerId,
                DataScopeUtils.listScope("dept_id", "owner_id"));
        if (customer == null) {
            throw new IllegalArgumentException("客户不存在");
        }
        return customer;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createCustomer(CrmCustomer customer) {
        validate(customer);
        CrmRecordSupport.create(customer, "customerId");
        customer.setUnsubscribeFlag(CrmRecordSupport.flag(customer.getUnsubscribeFlag()));
        enrichOwnerFromHr(customer);
        Localize.fillCustomerDefaults(customer, currentTenantId(), currentUserName(), now());
        boolean saved = save(customer);
        if (saved) {
            if (customer.getUnsubscribeFlag() == 1) {
                audit.record("CRM_MARKETING_CONSENT", "CRM_CUSTOMER:" + customer.getCustomerId(), "退订=1", true);
            }
            publishCustomerCreated(customer);
            refreshHealth(customer.getCustomerId());
        }
        return saved;
    }

    @Override
    @Audit(name = "更新客户")
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCustomer(CrmCustomer customer) {
        if (customer == null || customer.getCustomerId() == null) {
            throw new IllegalArgumentException("客户ID不能为空");
        }
        validate(customer);
        CrmCustomer persisted = getAccessibleCustomer(customer.getCustomerId());
        CrmRecordSupport.update(customer, persisted);
        if (customer.getUnsubscribeFlag() == null) {
            customer.setUnsubscribeFlag(persisted.getUnsubscribeFlag());
        }
        customer.setUnsubscribeFlag(CrmRecordSupport.flag(customer.getUnsubscribeFlag()));
        DataScopeUtils.assertOwnership(persisted, CrmCustomer::getOwnerId, "客户");
        if (customer.getPoolFlag() != null && !Objects.equals(customer.getPoolFlag(), persisted.getPoolFlag())) {
            throw new IllegalArgumentException("客户公海状态变更请走客户领取/公海释放流程");
        }
        if (StringUtils.hasText(customer.getStatus())
                && !Objects.equals(customer.getStatus(), persisted.getStatus())
                && ("POOL".equalsIgnoreCase(customer.getStatus()) || "POOL".equalsIgnoreCase(persisted.getStatus()))) {
            throw new IllegalArgumentException("客户公海状态变更请走客户领取/公海释放流程");
        }
        if (customer.getOwnerId() != null && !Objects.equals(customer.getOwnerId(), persisted.getOwnerId())) {
            throw new IllegalArgumentException("客户归属变更请走客户领取/公海指派流程");
        }
        if (StringUtils.hasText(customer.getLevelCode())
                && !Objects.equals(customer.getLevelCode(), persisted.getLevelCode())) {
            throw new IllegalArgumentException("客户分级变更请走审批流程");
        }
        customer.setTenantId(persisted.getTenantId());
        customer.setOwnerId(persisted.getOwnerId());
        customer.setOwnerName(persisted.getOwnerName());
        customer.setDeptId(customer.getDeptId() == null ? persisted.getDeptId() : customer.getDeptId());
        customer.setDeptName(StringUtils.hasText(customer.getDeptName()) ? customer.getDeptName() : persisted.getDeptName());
        customer.setPoolFlag(persisted.getPoolFlag());
        customer.setPooledTime(persisted.getPooledTime());
        customer.setOriginalOwnerId(persisted.getOriginalOwnerId());
        customer.setOriginalOwnerName(persisted.getOriginalOwnerName());
        preserveCustomerSensitiveAndOmittedFields(customer, persisted);
        if (!StringUtils.hasText(customer.getLevelCode())) {
            customer.setLevelCode(persisted.getLevelCode());
        }
        if (!StringUtils.hasText(customer.getStatus())) {
            customer.setStatus(persisted.getStatus());
        }
        customer.setUpdateBy(currentUserName());
        customer.setUpdateTime(now());
        int updatedRows = baseMapper.updateCustomerOptimistic(customer);
        if (updatedRows <= 0) {
            throw new IllegalStateException("客户数据已被他人修改，请刷新后重试");
        }
        if (!Objects.equals(customer.getUnsubscribeFlag(), persisted.getUnsubscribeFlag())) {
            audit.record("CRM_MARKETING_CONSENT", "CRM_CUSTOMER:" + customer.getCustomerId(), "退订=" + customer.getUnsubscribeFlag(), true);
        }
        refreshHealth(customer.getCustomerId());
        return true;
    }

    void preserveCustomerSensitiveAndOmittedFields(CrmCustomer customer, CrmCustomer persisted) {
        customer.setPhone(customer.getPhone() == null
            ? persisted.getPhone()
            : SensitiveUtils.preserveIfMasked(customer.getPhone(), persisted.getPhone(), SensitiveType.PHONE));
        customer.setEmail(customer.getEmail() == null
            ? persisted.getEmail()
            : SensitiveUtils.preserveIfMasked(customer.getEmail(), persisted.getEmail(), SensitiveType.EMAIL));
        customer.setAddress(customer.getAddress() == null
            ? persisted.getAddress()
            : SensitiveUtils.preserveIfMasked(customer.getAddress(), persisted.getAddress(), SensitiveType.ADDRESS));
        customer.setCreditCode(customer.getCreditCode() == null
            ? persisted.getCreditCode()
            : SensitiveUtils.preserveIfMasked(customer.getCreditCode(), persisted.getCreditCode(), SensitiveType.DEFAULT));
        if (customer.getCustomerType() == null) {
            customer.setCustomerType(persisted.getCustomerType());
        }
        if (customer.getSource() == null) {
            customer.setSource(persisted.getSource());
        }
        if (customer.getWebsite() == null) {
            customer.setWebsite(persisted.getWebsite());
        }
        if (customer.getProvince() == null) {
            customer.setProvince(persisted.getProvince());
        }
        if (customer.getCity() == null) {
            customer.setCity(persisted.getCity());
        }
        if (customer.getTerritoryId() == null) {
            customer.setTerritoryId(persisted.getTerritoryId());
        }
        if (customer.getMarketSegment() == null) {
            customer.setMarketSegment(persisted.getMarketSegment());
        }
        if (customer.getEmployeeScale() == null) {
            customer.setEmployeeScale(persisted.getEmployeeScale());
        }
        if (customer.getAnnualRevenue() == null) {
            customer.setAnnualRevenue(persisted.getAnnualRevenue());
        }
        if (customer.getCampaignId() == null) {
            customer.setCampaignId(persisted.getCampaignId());
        }
    }

    @Override
    @Audit(name = "删除客户", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCustomers(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        Long tenantId = currentTenantId();
        for (Long id : ids) {
            CrmCustomer customer = getAccessibleCustomer(id);
            assertCustomerDeletable(customer);
            boolean updated = update(new LambdaUpdateWrapper<CrmCustomer>()
                    .eq(CrmCustomer::getCustomerId, id)
                    .eq(CrmCustomer::getTenantId, tenantId)
                    .eq(CrmCustomer::getDeleted, CrmConstants.DelFlag.NORMAL)
                    .set(CrmCustomer::getDeleted, CrmConstants.DelFlag.DELETED)
                    .set(CrmCustomer::getUpdateBy, currentUserName())
                    .set(CrmCustomer::getUpdateTime, now()));
            if (!updated) {
                throw new IllegalStateException("客户删除失败: " + id);
            }
        }
        return true;
    }

    private void enrichOwnerFromHr(CrmCustomer customer) {
        if (customer == null || customer.getOwnerId() == null) {
            return;
        }
        try {
            R<HrEmployeeSummaryVO> response = remoteHrService.getEmployeeByUserId(customer.getOwnerId());
            if (response == null || !response.isSuccess() || response.getData() == null) {
                return;
            }
            HrEmployeeSummaryVO employee = response.getData();
            if (!employee.isActive()) {
                throw new IllegalArgumentException("客户归属员工已离职，请选择其它员工");
            }
            if (!StringUtils.hasText(customer.getOwnerName())) {
                customer.setOwnerName(employee.getEmployeeName());
            }
            if (customer.getDeptId() == null && employee.getDeptId() != null) {
                customer.setDeptId(employee.getDeptId());
                customer.setDeptName(employee.getDeptName());
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("enrichOwnerFromHr failed, ownerId={}, error={}", customer.getOwnerId(), ex.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refreshHealth(Long customerId) {
        if (customerId == null) {
            return;
        }
        CrmCustomer customer = getById(customerId);
        if (customer == null || !CrmConstants.DelFlag.NORMAL.equals(customer.getDeleted())) {
            return;
        }
        List<CrmActivity> activities = activityMapper.selectList(new LambdaQueryWrapper<CrmActivity>()
                .eq(CrmActivity::getCustomerId, customerId)
                .eq(CrmActivity::getDeleted, CrmConstants.DelFlag.NORMAL));
        List<CrmRenewal> renewals = renewalMapper.selectList(new LambdaQueryWrapper<CrmRenewal>()
                .eq(CrmRenewal::getCustomerId, customerId)
                .eq(CrmRenewal::getDeleted, CrmConstants.DelFlag.NORMAL));
        List<CrmReceivable> receivables = receivableMapper.selectList(new LambdaQueryWrapper<CrmReceivable>()
                .eq(CrmReceivable::getCustomerId, customerId)
                .eq(CrmReceivable::getDeleted, CrmConstants.DelFlag.NORMAL));
        List<CrmServiceTicket> tickets = serviceTicketMapper.selectList(new LambdaQueryWrapper<CrmServiceTicket>()
                .eq(CrmServiceTicket::getCustomerId, customerId)
                .eq(CrmServiceTicket::getDeleted, CrmConstants.DelFlag.NORMAL));
        healthService.refresh(customer, activities, renewals, receivables, tickets);
    }

    private void validate(CrmCustomer customer) {
        if (customer == null) {
            throw new IllegalArgumentException("客户不能为空");
        }
        String customerName = customer.getCustomerName();
        if (!StringUtils.hasText(customerName)) {
            throw new IllegalArgumentException("客户名称不能为空");
        }
        if (customerName.codePointCount(0, customerName.length()) > 120) {
            throw new IllegalArgumentException("客户名称不能超过120个字符");
        }
        profiles.validate(customer.getTerritoryId(), customer.getMarketSegment(), customer.getEmployeeScale(), customer.getAnnualRevenue(), customer.getCampaignId());
        if (!StringUtils.hasText(customer.getCustomerCode())) {
            customer.setCustomerCode(Localize.nextNo(CrmConstants.NoPrefix.CUSTOMER));
        }
        customer.setCustomerTags(normalizeTags(customer.getCustomerTags()));
        if (!StringUtils.hasText(customer.getHealthLevel())) {
            customer.setHealthLevel(CrmConstants.HealthLevel.GREEN);
        }
        if (!StringUtils.hasText(customer.getStatus())) {
            customer.setStatus(CrmConstants.CustomerStatus.ACTIVE);
        }
    }

    private String normalizeTags(String customerTags) {
        if (!StringUtils.hasText(customerTags)) {
            return null;
        }
        return Arrays.stream(customerTags.split("[,，]"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .distinct()
                .reduce((left, right) -> left + "," + right)
                .orElse(null);
    }

    private void assertCustomerDeletable(CrmCustomer customer) {
        if (customer == null || customer.getCustomerId() == null) {
            throw new IllegalArgumentException("客户不存在");
        }
        Long customerId = customer.getCustomerId();
        Long wonOpportunities = opportunityMapper.selectCount(new LambdaQueryWrapper<CrmOpportunity>()
                .eq(CrmOpportunity::getCustomerId, customerId)
                .eq(CrmOpportunity::getDeleted, CrmConstants.DelFlag.NORMAL)
                .eq(CrmOpportunity::getStage, CrmConstants.OpportunityStage.WON));
        if (wonOpportunities != null && wonOpportunities > 0) {
            throw new IllegalArgumentException("客户存在赢单商机，禁止删除");
        }
        Long activeOpportunities = opportunityMapper.selectCount(new LambdaQueryWrapper<CrmOpportunity>()
                .eq(CrmOpportunity::getCustomerId, customerId)
                .eq(CrmOpportunity::getDeleted, CrmConstants.DelFlag.NORMAL)
                .notIn(CrmOpportunity::getStage,
                        CrmConstants.OpportunityStage.WON,
                        CrmConstants.OpportunityStage.LOST));
        if (activeOpportunities != null && activeOpportunities > 0) {
            throw new IllegalArgumentException("客户存在有效商机，禁止删除");
        }
        Long quotes = quoteMapper.selectCount(new LambdaQueryWrapper<CrmQuote>()
                .eq(CrmQuote::getCustomerId, customerId)
                .eq(CrmQuote::getDeleted, CrmConstants.DelFlag.NORMAL));
        if (quotes != null && quotes > 0) {
            throw new IllegalArgumentException("客户存在报价记录，禁止删除");
        }
        Long unpaidReceivables = receivableMapper.selectCount(new LambdaQueryWrapper<CrmReceivable>()
                .eq(CrmReceivable::getCustomerId, customerId)
                .eq(CrmReceivable::getDeleted, CrmConstants.DelFlag.NORMAL)
                .ne(CrmReceivable::getStatus, CrmConstants.ReceivableStatus.RECEIVED));
        if (unpaidReceivables != null && unpaidReceivables > 0) {
            throw new IllegalArgumentException("客户存在未结清回款，禁止删除");
        }
    }

    private void publishCustomerCreated(CrmCustomer customer) {
        if (customer == null || customer.getCustomerId() == null) {
            return;
        }
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("customerId", customer.getCustomerId());
        fields.put("customerCode", customer.getCustomerCode());
        fields.put("customerName", customer.getCustomerName());
        fields.put("ownerId", customer.getOwnerId());
        fields.put("ownerName", customer.getOwnerName());
        fields.put("deptId", customer.getDeptId());
        fields.put("deptName", customer.getDeptName());
        fields.put("levelCode", customer.getLevelCode());
        fields.put("source", customer.getSource());
        crmEventPublisher.publish(CrmEventStreamConstants.EVENT_CUSTOMER_CREATED,
                customer.getTenantId(), fields);
    }
}
