package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaLicense;
import com.cloudflow.oa.domain.OaLicenseRenewal;
import com.cloudflow.oa.mapper.OaLicenseMapper;
import com.cloudflow.oa.mapper.OaLicenseRenewalMapper;
import com.cloudflow.oa.service.IOaLicenseRenewalService;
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
 * 证照续期申请服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaLicenseRenewalServiceImpl extends ServiceImpl<OaLicenseRenewalMapper, OaLicenseRenewal>
        implements IOaLicenseRenewalService {

    private final OaLicenseMapper licenseMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public PageResult<OaLicenseRenewal> queryPage(OaLicenseRenewal query, PageQuery pageQuery) {
        LambdaQueryWrapper<OaLicenseRenewal> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(query.getLicenseId() != null, OaLicenseRenewal::getLicenseId, query.getLicenseId())
                .eq(query.getApplicantId() != null, OaLicenseRenewal::getApplicantId, query.getApplicantId())
                .eq(StringUtils.hasText(query.getStatus()), OaLicenseRenewal::getStatus, query.getStatus())
                .like(StringUtils.hasText(query.getRenewalNo()), OaLicenseRenewal::getRenewalNo, query.getRenewalNo())
                .like(StringUtils.hasText(query.getLicenseName()), OaLicenseRenewal::getLicenseName, query.getLicenseName())
                .eq(OaLicenseRenewal::getDeleted, "0")
                .orderByDesc(OaLicenseRenewal::getCreateTime);
        Page<OaLicenseRenewal> page = page(pageQuery.build(), wrapper);
        return PageResult.build(page);
    }

    @Override
    public OaLicenseRenewal getRenewalInfo(Long id) {
        return requireRenewal(id);
    }

    @Override
    public String generateRenewalNo() {
        return OaCustodyBorrowSupport.generateDailySeqNo("XQ", baseMapper.getTodayRenewalMaxSeq());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createRenewal(OaLicenseRenewal renewal) {
        normalizeAndValidate(renewal);
        OaLicense license = requireLicense(renewal.getLicenseId());
        assertNoPendingRenewal(license.getLicenseId(), null);
        LocalDateTime now = LocalDateTime.now();
        renewal.setTenantId(OaCustodyBorrowSupport.resolveTenantId());
        renewal.setRenewalNo(generateRenewalNo());
        renewal.setLicenseName(license.getLicenseName());
        renewal.setLicenseNo(license.getLicenseNo());
        renewal.setOldIssueDate(license.getIssueDate());
        renewal.setOldExpireDate(license.getExpireDate());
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
    @Audit(name = "更新证照续期", diff = true, highRisk = true)
    public boolean updateRenewal(OaLicenseRenewal renewal) {
        if (renewal == null || renewal.getId() == null) {
            throw new IllegalArgumentException("续期申请ID不能为空");
        }
        OaLicenseRenewal persisted = requireRenewal(renewal.getId());
        OaCustodyBorrowSupport.assertDraftStatus(persisted.getStatus(), "编辑");
        normalizeAndValidate(renewal);
        OaLicense license = requireLicense(renewal.getLicenseId());
        assertNoPendingRenewal(license.getLicenseId(), renewal.getId());
        renewal.setTenantId(persisted.getTenantId());
        renewal.setRenewalNo(persisted.getRenewalNo());
        renewal.setLicenseName(license.getLicenseName());
        renewal.setLicenseNo(license.getLicenseNo());
        renewal.setOldIssueDate(license.getIssueDate());
        renewal.setOldExpireDate(license.getExpireDate());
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
    @Audit(name = "删除证照续期", highRisk = true)
    public boolean removeRenewals(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now();
        for (Long id : ids) {
            OaLicenseRenewal renewal = requireRenewal(id);
            OaCustodyBorrowSupport.assertDeletableStatus(renewal.getStatus(), "续期申请");
            OaLicenseRenewal update = new OaLicenseRenewal();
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
        OaLicenseRenewal renewal = requireRenewal(id);
        OaCustodyBorrowSupport.assertDraftStatus(renewal.getStatus(), "提交");
        requireLicense(renewal.getLicenseId());
        assertNoPendingRenewal(renewal.getLicenseId(), renewal.getId());
        compensateUserSnapshot(renewal);

        Map<String, Object> variables = new HashMap<>();
        variables.put("renewalId", renewal.getId());
        variables.put("renewalNo", renewal.getRenewalNo());
        variables.put("licenseName", renewal.getLicenseName());
        variables.put("oldExpireDate", OaCustodyBorrowSupport.formatDate(renewal.getOldExpireDate()));
        variables.put("newExpireDate", OaCustodyBorrowSupport.formatDate(renewal.getNewExpireDate()));
        variables.put("renewalReason", renewal.getRenewalReason());
        variables.put("userId", renewal.getApplicantId());
        variables.put("userName", renewal.getApplicantName());
        variables.put("deptName", renewal.getDeptName());

        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.LICENSE_RENEWAL,
                renewal.getId(),
                renewal.getRenewalNo(),
                "license_renewal",
                variables);

        renewal.setStatus(OaBorrowConstants.STATUS_APPROVING);
        renewal.setInstanceId(reservation);
        renewal.setUpdateBy(UserContext.getUserName());
        renewal.setUpdateTime(LocalDateTime.now());
        return updateById(renewal);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "取消证照续期", highRisk = true)
    public boolean cancelRenewal(Long id) {
        OaLicenseRenewal renewal = requireRenewal(id);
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
                    OaBusinessTypes.LICENSE_RENEWAL,
                    renewal.getId(),
                    previousStatus,
                    instanceId,
                    "申请人取消证照续期申请");
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveRenewal(Long id, String processInstanceId) {
        OaLicenseRenewal renewal = requireRenewal(id);
        if (!OaCustodyBorrowSupport.isApprovingStatus(renewal.getStatus())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<OaLicenseRenewal> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(OaLicenseRenewal::getId, id)
                .eq(OaLicenseRenewal::getInstanceId, processInstanceId)
                .in(OaLicenseRenewal::getStatus, OaCustodyBorrowSupport.APPROVING_STATUSES)
                .set(OaLicenseRenewal::getStatus, OaBorrowConstants.STATUS_APPROVED)
                .set(OaLicenseRenewal::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaLicenseRenewal::getUpdateTime, now);
        if (!update(null, wrapper)) {
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "证照续期", id, renewal.getInstanceId(), processInstanceId)) {
                return;
            }
            throw new IllegalStateException("证照续期审批结果回写失败，businessId=" + id);
        }

        OaLicense license = requireLicense(renewal.getLicenseId());
        license.setIssueDate(renewal.getNewIssueDate());
        license.setExpireDate(renewal.getNewExpireDate());
        if (StringUtils.hasText(renewal.getAttachmentUrl())) {
            license.setAttachmentUrl(renewal.getAttachmentUrl());
        }
        license.setUpdateBy(WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        license.setUpdateTime(now);
        licenseMapper.updateById(license);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectRenewal(Long id, String processInstanceId) {
        OaLicenseRenewal renewal = requireRenewal(id);
        LambdaUpdateWrapper<OaLicenseRenewal> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(OaLicenseRenewal::getId, id)
                .eq(OaLicenseRenewal::getInstanceId, processInstanceId)
                .set(OaLicenseRenewal::getStatus, OaBorrowConstants.STATUS_REJECTED)
                .set(OaLicenseRenewal::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaLicenseRenewal::getUpdateTime, LocalDateTime.now());
        if (!update(null, wrapper)) {
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "证照续期", id, renewal.getInstanceId(), processInstanceId)) {
                return;
            }
            throw new IllegalStateException("证照续期审批结果回写失败，businessId=" + id);
        }
    }

    private void normalizeAndValidate(OaLicenseRenewal renewal) {
        if (renewal == null) {
            throw new IllegalArgumentException("续期申请不能为空");
        }
        if (renewal.getLicenseId() == null) {
            throw new IllegalArgumentException("请选择证照");
        }
        OaCustodyBorrowSupport.validateRenewalDatesAndReason(
                renewal.getNewIssueDate(), renewal.getNewExpireDate(), renewal.getRenewalReason());
        renewal.setAttachmentUrl(OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(renewal.getAttachmentUrl(), "证照续期附件"));
    }

    private OaLicenseRenewal requireRenewal(Long id) {
        OaLicenseRenewal renewal = getById(id);
        if (renewal == null || !Integer.valueOf(0).equals(renewal.getDeleted())) {
            throw new IllegalArgumentException("续期申请不存在");
        }
        return renewal;
    }

    private OaLicense requireLicense(Long licenseId) {
        OaLicense license = licenseMapper.selectById(licenseId);
        if (license == null) {
            throw new IllegalArgumentException("证照不存在");
        }
        OaCustodyBorrowSupport.assertResourceRenewable(license.getDeleted(), license.getStatus(), "证照");
        return license;
    }

    private void assertNoPendingRenewal(Long licenseId, Long currentId) {
        long count = baseMapper.countPendingRenewal(currentId, licenseId, OaCustodyBorrowSupport.APPROVING_STATUSES);
        if (count > 0L) {
            throw new IllegalArgumentException("该证照已有审批中的续期申请");
        }
    }

    private void compensateUserSnapshot(OaLicenseRenewal renewal) {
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
