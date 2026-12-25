package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaSeal;
import com.cloudflow.oa.domain.OaSealRenewal;
import com.cloudflow.oa.mapper.OaSealMapper;
import com.cloudflow.oa.mapper.OaSealRenewalMapper;
import com.cloudflow.oa.service.IOaSealRenewalService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.util.OaAttachmentUrlUtils;
import com.cloudflow.oa.util.OaBorrowConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 印章续期申请服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaSealRenewalServiceImpl extends ServiceImpl<OaSealRenewalMapper, OaSealRenewal>
        implements IOaSealRenewalService {

    private final OaSealMapper sealMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public PageResult<OaSealRenewal> queryPage(OaSealRenewal query, PageQuery pageQuery) {
        LambdaQueryWrapper<OaSealRenewal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(query.getSealId() != null, OaSealRenewal::getSealId, query.getSealId())
                .eq(query.getApplicantId() != null, OaSealRenewal::getApplicantId, query.getApplicantId())
                .eq(StringUtils.hasText(query.getStatus()), OaSealRenewal::getStatus, query.getStatus())
                .like(StringUtils.hasText(query.getRenewalNo()), OaSealRenewal::getRenewalNo, query.getRenewalNo())
                .like(StringUtils.hasText(query.getSealName()), OaSealRenewal::getSealName, query.getSealName())
                .eq(OaSealRenewal::getDeleted, "0")
                .orderByDesc(OaSealRenewal::getCreateTime);
        Page<OaSealRenewal> page = page(pageQuery.build(), wrapper);
        return PageResult.build(page);
    }

    @Override
    public OaSealRenewal getRenewalInfo(Long id) {
        return requireRenewal(id);
    }

    @Override
    public String generateRenewalNo() {
        return OaCustodyBorrowSupport.generateDailySeqNo("YZ", baseMapper.getTodayRenewalMaxSeq());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createRenewal(OaSealRenewal renewal) {
        normalizeAndValidate(renewal);
        OaSeal seal = requireSeal(renewal.getSealId());
        assertNoPendingRenewal(seal.getSealId(), null);
        LocalDateTime now = LocalDateTime.now();
        renewal.setTenantId(OaCustodyBorrowSupport.resolveTenantId());
        renewal.setRenewalNo(generateRenewalNo());
        renewal.setSealName(seal.getSealName());
        renewal.setSealNo(seal.getSealNo());
        renewal.setOldIssueDate(seal.getIssueDate());
        renewal.setOldExpireDate(seal.getExpireDate());
        renewal.setApplicantId(UserContext.getUserId());
        renewal.setApplicantName(UserContext.getUserName());
        renewal.setDeptId(UserContext.getDeptId());
        renewal.setDeptName(UserContext.getDeptName());
        renewal.setStatus(OaBorrowConstants.STATUS_DRAFT);
        renewal.setDeleted(0);
        renewal.setCreateBy(UserContext.getUserName());
        renewal.setCreateTime(now);
        renewal.setUpdateBy(UserContext.getUserName());
        renewal.setUpdateTime(now);
        return save(renewal);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新印章续期", diff = true, highRisk = true)
    public boolean updateRenewal(OaSealRenewal renewal) {
        if (renewal == null || renewal.getId() == null) {
            throw new IllegalArgumentException("续期申请ID不能为空");
        }
        OaSealRenewal persisted = requireRenewal(renewal.getId());
        OaCustodyBorrowSupport.assertDraftStatus(persisted.getStatus(), "编辑");
        normalizeAndValidate(renewal);
        OaSeal seal = requireSeal(renewal.getSealId());
        assertNoPendingRenewal(seal.getSealId(), renewal.getId());
        renewal.setTenantId(persisted.getTenantId());
        renewal.setRenewalNo(persisted.getRenewalNo());
        renewal.setSealName(seal.getSealName());
        renewal.setSealNo(seal.getSealNo());
        renewal.setOldIssueDate(seal.getIssueDate());
        renewal.setOldExpireDate(seal.getExpireDate());
        renewal.setApplicantId(persisted.getApplicantId());
        renewal.setApplicantName(persisted.getApplicantName());
        renewal.setDeptId(persisted.getDeptId());
        renewal.setDeptName(persisted.getDeptName());
        renewal.setStatus(OaBorrowConstants.STATUS_DRAFT);
        renewal.setDeleted(0);
        renewal.setUpdateBy(UserContext.getUserName());
        renewal.setUpdateTime(LocalDateTime.now());
        return updateById(renewal);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "删除印章续期", highRisk = true)
    public boolean removeRenewals(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now();
        for (Long id : ids) {
            OaSealRenewal renewal = requireRenewal(id);
            OaCustodyBorrowSupport.assertDeletableStatus(renewal.getStatus(), "续期申请");
            OaSealRenewal update = new OaSealRenewal();
            update.setId(id);
            update.setDeleted(1);
            update.setUpdateBy(UserContext.getUserName());
            update.setUpdateTime(now);
            updateById(update);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean submitRenewal(Long id) {
        OaSealRenewal renewal = requireRenewal(id);
        OaCustodyBorrowSupport.assertDraftStatus(renewal.getStatus(), "提交");
        requireSeal(renewal.getSealId());
        assertNoPendingRenewal(renewal.getSealId(), renewal.getId());
        compensateUserSnapshot(renewal);

        Map<String, Object> variables = new HashMap<>();
        variables.put("renewalId", renewal.getId());
        variables.put("renewalNo", renewal.getRenewalNo());
        variables.put("sealName", renewal.getSealName());
        variables.put("oldExpireDate", OaCustodyBorrowSupport.formatDate(renewal.getOldExpireDate()));
        variables.put("newExpireDate", OaCustodyBorrowSupport.formatDate(renewal.getNewExpireDate()));
        variables.put("renewalReason", renewal.getRenewalReason());
        variables.put("userId", renewal.getApplicantId());
        variables.put("userName", renewal.getApplicantName());
        variables.put("deptName", renewal.getDeptName());

        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.SEAL_RENEWAL,
                renewal.getId(),
                renewal.getRenewalNo(),
                "seal_renewal",
                variables);

        renewal.setStatus(OaBorrowConstants.STATUS_APPROVING);
        renewal.setInstanceId(reservation);
        renewal.setUpdateBy(UserContext.getUserName());
        renewal.setUpdateTime(LocalDateTime.now());
        return updateById(renewal);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "取消印章续期", highRisk = true)
    public boolean cancelRenewal(Long id) {
        OaSealRenewal renewal = requireRenewal(id);
        OaCustodyBorrowSupport.assertCancellableStatus(renewal.getStatus(), "续期申请");
        String previousStatus = renewal.getStatus();
        String instanceId = renewal.getInstanceId();
        renewal.setStatus(OaBorrowConstants.STATUS_CANCELLED);
        renewal.setUpdateBy(UserContext.getUserName());
        renewal.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(renewal);
        if (updated) {
            OaCustodyBorrowSupport.cancelWorkflowIfNeeded(
                    oaWorkflowBridgeService,
                    OaBusinessTypes.SEAL_RENEWAL,
                    renewal.getId(),
                    previousStatus,
                    instanceId,
                    "申请人取消印章续期申请");
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    // M1-5: 防并发冲突
    @DistributedLock(key = "'seal:renewal:' + #id + ':approve'")
    public void approveRenewal(Long id, String processInstanceId) {
        OaSealRenewal renewal = requireRenewal(id);
        if (!OaCustodyBorrowSupport.isApprovingStatus(renewal.getStatus())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<OaSealRenewal> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(OaSealRenewal::getId, id)
                .eq(OaSealRenewal::getInstanceId, processInstanceId)
                .in(OaSealRenewal::getStatus, OaCustodyBorrowSupport.APPROVING_STATUSES)
                .set(OaSealRenewal::getStatus, OaBorrowConstants.STATUS_APPROVED)
                .set(OaSealRenewal::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaSealRenewal::getUpdateTime, now);
        if (!update(null, wrapper)) {
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "印章续期", id, renewal.getInstanceId(), processInstanceId)) {
                return;
            }
            throw new IllegalStateException("印章续期审批结果回写失败，businessId=" + id);
        }

        OaSeal seal = requireSeal(renewal.getSealId());
        seal.setIssueDate(renewal.getNewIssueDate());
        seal.setExpireDate(renewal.getNewExpireDate());
        if (StringUtils.hasText(renewal.getAttachmentUrl())) {
            seal.setAttachmentUrl(renewal.getAttachmentUrl());
        }
        seal.setUpdateBy(WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        seal.setUpdateTime(now);
        sealMapper.updateById(seal);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectRenewal(Long id, String processInstanceId) {
        OaSealRenewal renewal = requireRenewal(id);
        LambdaUpdateWrapper<OaSealRenewal> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(OaSealRenewal::getId, id)
                .eq(OaSealRenewal::getInstanceId, processInstanceId)
                .set(OaSealRenewal::getStatus, OaBorrowConstants.STATUS_REJECTED)
                .set(OaSealRenewal::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaSealRenewal::getUpdateTime, LocalDateTime.now());
        if (!update(null, wrapper)) {
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "印章续期", id, renewal.getInstanceId(), processInstanceId)) {
                return;
            }
            throw new IllegalStateException("印章续期审批结果回写失败，businessId=" + id);
        }
    }

    private void normalizeAndValidate(OaSealRenewal renewal) {
        if (renewal == null) {
            throw new IllegalArgumentException("续期申请不能为空");
        }
        if (renewal.getSealId() == null) {
            throw new IllegalArgumentException("请选择印章");
        }
        OaCustodyBorrowSupport.validateRenewalDatesAndReason(
                renewal.getNewIssueDate(), renewal.getNewExpireDate(), renewal.getRenewalReason());
        renewal.setAttachmentUrl(OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(renewal.getAttachmentUrl(), "印章续期附件"));
    }

    private OaSealRenewal requireRenewal(Long id) {
        OaSealRenewal renewal = getById(id);
        if (renewal == null || !Integer.valueOf(0).equals(renewal.getDeleted())) {
            throw new IllegalArgumentException("续期申请不存在");
        }
        return renewal;
    }

    private OaSeal requireSeal(Long sealId) {
        OaSeal seal = sealMapper.selectById(sealId);
        if (seal == null) {
            throw new IllegalArgumentException("印章不存在");
        }
        OaCustodyBorrowSupport.assertResourceRenewable(seal.getDeleted(), seal.getStatus(), "印章");
        return seal;
    }

    private void assertNoPendingRenewal(Long sealId, Long currentId) {
        long count = baseMapper.countPendingRenewal(currentId, sealId, OaCustodyBorrowSupport.APPROVING_STATUSES);
        if (count > 0L) {
            throw new IllegalArgumentException("该印章已有审批中的续期申请");
        }
    }

    private void compensateUserSnapshot(OaSealRenewal renewal) {
        if (renewal.getTenantId() == null) {
            renewal.setTenantId(OaCustodyBorrowSupport.resolveTenantId());
        }
        if (renewal.getApplicantId() == null) {
            renewal.setApplicantId(UserContext.getUserId());
        }
        if (!StringUtils.hasText(renewal.getApplicantName())) {
            renewal.setApplicantName(UserContext.getUserName());
        }
        if (renewal.getDeptId() == null) {
            renewal.setDeptId(UserContext.getDeptId());
        }
        if (!StringUtils.hasText(renewal.getDeptName())) {
            renewal.setDeptName(UserContext.getDeptName());
        }
    }
}
