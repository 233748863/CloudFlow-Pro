package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.oa.domain.OaContractMilestone;
import com.cloudflow.oa.domain.OaContractPaymentSchedule;
import com.cloudflow.oa.domain.vo.ContractOverdueRiskVO;
import com.cloudflow.oa.mapper.OaContractMilestoneMapper;
import com.cloudflow.oa.mapper.OaContractPaymentScheduleMapper;
import com.cloudflow.oa.service.IOaContractMilestoneService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * OA-P1-1 合同履约里程碑 + 付款计划实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaContractMilestoneServiceImpl implements IOaContractMilestoneService {

    private static final Long DEFAULT_TENANT_ID = 100000L;

    private final OaContractMilestoneMapper milestoneMapper;
    private final OaContractPaymentScheduleMapper paymentMapper;
    private final ContractPortalSelectionMaintenance portalSelections;

    @Override
    public Page<OaContractMilestone> pageMilestones(Long contractId, String status, Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<OaContractMilestone> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaContractMilestone::getDeleted, 0);
        if (contractId != null) {
            wrapper.eq(OaContractMilestone::getContractId, contractId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(OaContractMilestone::getStatus, status);
        }
        wrapper.orderByAsc(OaContractMilestone::getMilestoneNo)
                .orderByAsc(OaContractMilestone::getId);
        return milestoneMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public List<OaContractMilestone> listByContract(Long contractId) {
        if (contractId == null) {
            return List.of();
        }
        return milestoneMapper.selectByContractId(contractId);
    }

    @Override
    @Transactional
    public boolean saveMilestone(OaContractMilestone milestone) {
        if (milestone == null || milestone.getContractId() == null
                || !StringUtils.hasText(milestone.getMilestoneName())) {
            throw new IllegalArgumentException("合同ID与里程碑名称必填");
        }
        if (milestone.getTenantId() == null) {
            milestone.setTenantId(DEFAULT_TENANT_ID);
        }
        if (!StringUtils.hasText(milestone.getStatus())) {
            milestone.setStatus("PENDING");
        }
        if (!StringUtils.hasText(milestone.getMilestoneType())) {
            milestone.setMilestoneType("DELIVERY");
        }
        if (milestone.getMilestoneNo() == null) {
            milestone.setMilestoneNo(1);
        }
        milestone.setCreateBy(UserContext.getUserName());
        milestone.setUpdateBy(UserContext.getUserName());
        return milestoneMapper.insert(milestone) > 0;
    }

    @Override
    @Transactional
    @Audit(name = "更新合同里程碑", diff = true, highRisk = true)
    public boolean updateMilestone(OaContractMilestone milestone) {
        if (milestone == null || milestone.getId() == null) {
            throw new IllegalArgumentException("ID 必填");
        }
        OaContractMilestone previous = OaRecordSupport.active(milestoneMapper.selectById(milestone.getId()));
        portalSelections.lockContract(previous.getContractId());
        if (milestone.getContractId() != null) {
            OaRecordSupport.same(previous.getContractId(), milestone.getContractId(), "关键节点不能更换合同");
        }
        if (milestone.getTenantId() != null) {
            OaRecordSupport.same(previous.getTenantId(), milestone.getTenantId(), "关键节点不能更换租户");
        }
        if (milestone.getDeleted() != null && milestone.getDeleted() != 0) {
            throw new IllegalArgumentException("删除关键节点须使用删除操作");
        }
        milestone.setUpdateBy(UserContext.getUserName());
        milestone.setUpdateTime(LocalDateTime.now());
        return milestoneMapper.updateById(milestone) > 0;
    }

    @Override
    @Transactional
    @Audit(name = "删除合同里程碑", highRisk = true)
    public boolean removeMilestone(Long id) {
        if (id == null) {
            return false;
        }
        OaContractMilestone exist = milestoneMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        portalSelections.forget(exist.getContractId(), ContractPortalSelectionMaintenance.Kind.MILESTONE, id);
        exist.setDeleted(1);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        OaRecordSupport.saved(milestoneMapper.updateById(exist));
        return true;
    }

    @Override
    @Transactional
    public boolean completeMilestone(Long id, String remark) {
        OaContractMilestone exist = milestoneMapper.selectById(id);
        if (exist == null || (exist.getDeleted() != null && exist.getDeleted() == 1)) {
            return false;
        }
        exist.setActualDate(LocalDate.now());
        exist.setStatus("DONE");
        if (StringUtils.hasText(remark)) {
            exist.setCompletionRemark(remark);
        }
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        return milestoneMapper.updateById(exist) > 0;
    }

    @Override
    public Page<OaContractPaymentSchedule> pagePayments(Long contractId, String status, Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<OaContractPaymentSchedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaContractPaymentSchedule::getDeleted, 0);
        if (contractId != null) {
            wrapper.eq(OaContractPaymentSchedule::getContractId, contractId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(OaContractPaymentSchedule::getStatus, status);
        }
        wrapper.orderByAsc(OaContractPaymentSchedule::getPaymentNo)
                .orderByAsc(OaContractPaymentSchedule::getId);
        return paymentMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public List<OaContractPaymentSchedule> listPaymentsByContract(Long contractId) {
        if (contractId == null) {
            return List.of();
        }
        return paymentMapper.selectByContractId(contractId);
    }

    @Override
    @Transactional
    public boolean savePayment(OaContractPaymentSchedule schedule) {
        if (schedule == null || schedule.getContractId() == null
                || !StringUtils.hasText(schedule.getPaymentName())
                || schedule.getPlanDate() == null || schedule.getAmount() == null) {
            throw new IllegalArgumentException("合同ID/名称/计划日期/金额必填");
        }
        if (schedule.getTenantId() == null) {
            schedule.setTenantId(DEFAULT_TENANT_ID);
        }
        if (!StringUtils.hasText(schedule.getStatus())) {
            schedule.setStatus("PENDING");
        }
        if (!StringUtils.hasText(schedule.getCurrency())) {
            schedule.setCurrency("CNY");
        }
        if (schedule.getPaymentNo() == null) {
            schedule.setPaymentNo(1);
        }
        schedule.setCreateBy(UserContext.getUserName());
        schedule.setUpdateBy(UserContext.getUserName());
        return paymentMapper.insert(schedule) > 0;
    }

    @Override
    @Transactional
    @Audit(name = "更新付款计划", diff = true, highRisk = true)
    public boolean updatePayment(OaContractPaymentSchedule schedule) {
        if (schedule == null || schedule.getId() == null) {
            throw new IllegalArgumentException("ID 必填");
        }
        OaContractPaymentSchedule previous = OaRecordSupport.active(paymentMapper.selectById(schedule.getId()));
        portalSelections.lockContract(previous.getContractId());
        if (schedule.getContractId() != null) {
            OaRecordSupport.same(previous.getContractId(), schedule.getContractId(), "付款计划不能更换合同");
        }
        if (schedule.getTenantId() != null) {
            OaRecordSupport.same(previous.getTenantId(), schedule.getTenantId(), "付款计划不能更换租户");
        }
        if (schedule.getDeleted() != null && schedule.getDeleted() != 0) {
            throw new IllegalArgumentException("删除付款计划须使用删除操作");
        }
        schedule.setUpdateBy(UserContext.getUserName());
        schedule.setUpdateTime(LocalDateTime.now());
        return paymentMapper.updateById(schedule) > 0;
    }

    @Override
    @Transactional
    @Audit(name = "删除付款计划", highRisk = true)
    public boolean removePayment(Long id) {
        if (id == null) {
            return false;
        }
        OaContractPaymentSchedule exist = paymentMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        portalSelections.forget(exist.getContractId(), ContractPortalSelectionMaintenance.Kind.PAYMENT, id);
        exist.setDeleted(1);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        OaRecordSupport.saved(paymentMapper.updateById(exist));
        return true;
    }

    @Override
    @Transactional
    @DistributedLock(key = "'contract:payment:' + #id + ':pay'", waitMs = 500, leaseMs = 15000)
    public boolean payPayment(Long id, BigDecimal actualAmount, String remark) {
        OaContractPaymentSchedule exist = paymentMapper.selectById(id);
        if (exist == null || (exist.getDeleted() != null && exist.getDeleted() == 1)) {
            return false;
        }
        exist.setActualDate(LocalDate.now());
        exist.setActualAmount(actualAmount != null ? actualAmount : exist.getAmount());
        exist.setStatus("PAID");
        if (StringUtils.hasText(remark)) {
            exist.setRemark(remark);
        }
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        return paymentMapper.updateById(exist) > 0;
    }

    @Override
    public List<ContractOverdueRiskVO> loadOverdueRiskItems(int limit) {
        if (limit <= 0) {
            limit = 8;
        }
        List<ContractOverdueRiskVO> risks = new ArrayList<>();
        LocalDate today = LocalDate.now();

        List<OaContractMilestone> overdueMilestones = milestoneMapper.selectOverdueMilestones(today, limit);
        for (OaContractMilestone m : overdueMilestones) {
            ContractOverdueRiskVO item = new ContractOverdueRiskVO();
            item.setId("milestone:" + m.getId());
            item.setTitle("合同履约逾期: " + m.getMilestoneName());
            item.setDescription("计划完成 " + m.getPlannedDate() + "，当前状态 " + m.getStatus());
            item.setLevel("HIGH");
            item.setBusinessType("CONTRACT_MILESTONE");
            item.setBusinessId(m.getContractId());
            item.setOwnerName(m.getOwnerName());
            risks.add(item);
        }

        List<OaContractPaymentSchedule> overduePayments = paymentMapper.selectOverduePayments(today, limit);
        for (OaContractPaymentSchedule p : overduePayments) {
            ContractOverdueRiskVO item = new ContractOverdueRiskVO();
            item.setId("payment:" + p.getId());
            item.setTitle("付款节点逾期: " + p.getPaymentName());
            item.setDescription("计划付款日 " + p.getPlanDate() + "，金额 " + p.getAmount());
            item.setLevel("HIGH");
            item.setBusinessType("CONTRACT_PAYMENT");
            item.setBusinessId(p.getContractId());
            item.setOwnerName(p.getPayeeName());
            risks.add(item);
        }
        return risks.stream().limit(limit).toList();
    }
}
