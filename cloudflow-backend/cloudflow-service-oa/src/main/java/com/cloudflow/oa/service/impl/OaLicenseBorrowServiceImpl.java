package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaBorrowReminderLog;
import com.cloudflow.oa.domain.OaLicense;
import com.cloudflow.oa.domain.OaLicenseBorrow;
import com.cloudflow.oa.domain.OaLicenseHandoverLog;
import com.cloudflow.oa.mapper.OaBorrowReminderLogMapper;
import com.cloudflow.oa.mapper.OaLicenseBorrowMapper;
import com.cloudflow.oa.mapper.OaLicenseHandoverLogMapper;
import com.cloudflow.oa.mapper.OaLicenseMapper;
import com.cloudflow.oa.service.IOaLicenseBorrowService;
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
 * 证照借用服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaLicenseBorrowServiceImpl extends ServiceImpl<OaLicenseBorrowMapper, OaLicenseBorrow>
        implements IOaLicenseBorrowService {

    private final OaLicenseMapper licenseMapper;
    private final OaLicenseHandoverLogMapper handoverLogMapper;
    private final OaBorrowReminderLogMapper reminderLogMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;
    private final MessageSender sysNoticeService;

    @Override
    public PageResult<OaLicenseBorrow> queryPage(OaLicenseBorrow query, PageQuery pageQuery) {
        Page<OaLicenseBorrow> page = baseMapper.selectPageByDataScope(pageQuery.build(), query, DataScopeUtils.listScope());
        return PageResult.build(page);
    }

    @Override
    public PageResult<OaLicenseBorrow> queryOverduePage(PageQuery pageQuery) {
        OaLicenseBorrow query = new OaLicenseBorrow();
        query.setStatus(OaBorrowConstants.STATUS_OVERDUE);
        return queryPage(query, pageQuery);
    }

    @Override
    public OaLicenseBorrow getBorrowInfo(Long id) {
        return requireBorrow(id);
    }

    @Override
    public List<OaLicenseHandoverLog> listHandoverLogs(Long borrowId) {
        return handoverLogMapper.selectList(new LambdaQueryWrapper<OaLicenseHandoverLog>()
                .eq(OaLicenseHandoverLog::getBorrowId, borrowId)
                .orderByDesc(OaLicenseHandoverLog::getActionTime));
    }

    @Override
    public List<OaBorrowReminderLog> listReminderLogs(Long borrowId) {
        return reminderLogMapper.selectList(new LambdaQueryWrapper<OaBorrowReminderLog>()
                .eq(OaBorrowReminderLog::getBusinessType, OaBorrowConstants.BUSINESS_TYPE_LICENSE)
                .eq(OaBorrowReminderLog::getBusinessId, borrowId)
                .orderByDesc(OaBorrowReminderLog::getReminderTime));
    }

    @Override
    public String generateBorrowNo() {
        return OaCustodyBorrowSupport.generateDailySeqNo("ZZ", licenseMapper.getTodayBorrowMaxSeq());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createBorrow(OaLicenseBorrow borrow) {
        normalizeAndValidate(borrow);
        OaLicense license = requireAvailableLicense(borrow.getLicenseId(), false);
        assertNoReservationConflict(null, borrow.getLicenseId(),
                OaCustodyBorrowSupport.resolveBorrowTime(borrow.getExpectedBorrowTime()),
                borrow.getExpectedReturnTime());
        LocalDateTime now = LocalDateTime.now();
        borrow.setTenantId(OaCustodyBorrowSupport.resolveTenantId());
        borrow.setBorrowNo(generateBorrowNo());
        borrow.setLicenseName(license.getLicenseName());
        borrow.setUserId(UserContext.getUserId());
        borrow.setUserName(UserContext.getUserName());
        borrow.setDeptId(UserContext.getDeptId());
        borrow.setDeptName(UserContext.getDeptName());
        borrow.setStatus(OaBorrowConstants.STATUS_DRAFT);
        borrow.setDeleted(0);
        borrow.setCreateBy(UserContext.getUserName());
        borrow.setCreateTime(now);
        borrow.setUpdateBy(UserContext.getUserName());
        borrow.setUpdateTime(now);
        return save(borrow);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新证照借用", diff = true, highRisk = true)
    public boolean updateBorrow(OaLicenseBorrow borrow) {
        if (borrow == null || borrow.getId() == null) {
            throw new IllegalArgumentException("证照借用申请ID不能为空");
        }
        OaLicenseBorrow persisted = requireBorrow(borrow.getId());
        OaCustodyBorrowSupport.assertDraftStatus(persisted.getStatus(), "编辑");
        normalizeAndValidate(borrow);
        OaLicense license = requireAvailableLicense(borrow.getLicenseId(), false);
        assertNoReservationConflict(borrow.getId(), borrow.getLicenseId(),
                OaCustodyBorrowSupport.resolveBorrowTime(borrow.getExpectedBorrowTime()),
                borrow.getExpectedReturnTime());
        borrow.setBorrowNo(persisted.getBorrowNo());
        borrow.setLicenseName(license.getLicenseName());
        borrow.setUserId(persisted.getUserId());
        borrow.setUserName(persisted.getUserName());
        borrow.setDeptId(persisted.getDeptId());
        borrow.setDeptName(persisted.getDeptName());
        borrow.setStatus(OaBorrowConstants.STATUS_DRAFT);
        borrow.setDeleted(0);
        borrow.setUpdateBy(UserContext.getUserName());
        borrow.setUpdateTime(LocalDateTime.now());
        return updateById(borrow);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "删除证照借用", highRisk = true)
    public boolean removeBorrows(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now();
        for (Long id : ids) {
            OaLicenseBorrow borrow = requireBorrow(id);
            OaCustodyBorrowSupport.assertDeletableStatus(borrow.getStatus(), "证照借用申请");
            OaLicenseBorrow update = new OaLicenseBorrow();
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
    public boolean submitBorrow(Long id) {
        OaLicenseBorrow borrow = requireBorrow(id);
        OaCustodyBorrowSupport.assertDraftStatus(borrow.getStatus(), "提交");
        requireAvailableLicense(borrow.getLicenseId(), false);
        assertNoReservationConflict(borrow.getId(), borrow.getLicenseId(),
                OaCustodyBorrowSupport.resolveBorrowTime(borrow.getExpectedBorrowTime()),
                borrow.getExpectedReturnTime());
        compensateUserSnapshot(borrow);

        Map<String, Object> variables = new HashMap<>();
        variables.put("borrowId", borrow.getId());
        variables.put("borrowNo", borrow.getBorrowNo());
        variables.put("licenseName", borrow.getLicenseName());
        variables.put("purpose", borrow.getPurpose());
        variables.put("userId", borrow.getUserId());
        variables.put("userName", borrow.getUserName());
        variables.put("deptName", borrow.getDeptName());
        variables.put("expectedReturnTime", OaCustodyBorrowSupport.formatDateTime(borrow.getExpectedReturnTime()));

        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.LICENSE_BORROW,
                borrow.getId(),
                borrow.getBorrowNo(),
                "license_borrow",
                variables);

        borrow.setStatus(OaBorrowConstants.STATUS_APPROVING);
        borrow.setInstanceId(reservation);
        borrow.setUpdateBy(UserContext.getUserName());
        borrow.setUpdateTime(LocalDateTime.now());
        return updateById(borrow);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "取消证照借用", highRisk = true)
    public boolean cancelBorrow(Long id) {
        OaLicenseBorrow borrow = requireBorrow(id);
        OaCustodyBorrowSupport.assertCancellableStatus(borrow.getStatus(), "证照借用申请");
        String previousStatus = borrow.getStatus();
        String instanceId = borrow.getInstanceId();
        borrow.setStatus(OaBorrowConstants.STATUS_CANCELLED);
        borrow.setUpdateBy(UserContext.getUserName());
        borrow.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(borrow);
        if (updated) {
            OaCustodyBorrowSupport.cancelWorkflowIfNeeded(
                    oaWorkflowBridgeService,
                    OaBusinessTypes.LICENSE_BORROW,
                    borrow.getId(),
                    previousStatus,
                    instanceId,
                    "申请人取消证照借用申请");
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmBorrow(Long id, String remark) {
        return confirmBorrow(id, remark, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmBorrow(Long id, String remark, String attachmentUrl) {
        OaLicenseBorrow borrow = requireBorrow(id);
        OaCustodyBorrowSupport.assertApprovedForBorrow(borrow.getStatus(), "证照借用申请");
        OaLicense license = requireAvailableLicense(borrow.getLicenseId(), true);
        LocalDateTime now = LocalDateTime.now();
        borrow.setStatus(OaBorrowConstants.STATUS_BORROWED);
        borrow.setActualBorrowTime(now);
        borrow.setHandlerId(UserContext.getUserId());
        borrow.setHandlerName(UserContext.getUserName());
        borrow.setUpdateBy(UserContext.getUserName());
        borrow.setUpdateTime(now);
        updateById(borrow);

        license.setStatus(OaBorrowConstants.RESOURCE_BORROWED);
        license.setUpdateBy(UserContext.getUserName());
        license.setUpdateTime(now);
        licenseMapper.updateById(license);

        insertHandoverLog(borrow, OaBorrowConstants.HANDOVER_BORROW, remark, attachmentUrl, now);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmReturn(Long id, String remark) {
        return confirmReturn(id, remark, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmReturn(Long id, String remark, String attachmentUrl) {
        OaLicenseBorrow borrow = requireBorrow(id);
        OaCustodyBorrowSupport.assertBorrowedOrOverdue(borrow.getStatus(), "证照借用申请", "归还");
        OaLicense license = licenseMapper.selectById(borrow.getLicenseId());
        LocalDateTime now = LocalDateTime.now();
        borrow.setStatus(OaBorrowConstants.STATUS_RETURNED);
        borrow.setActualReturnTime(now);
        borrow.setHandlerId(UserContext.getUserId());
        borrow.setHandlerName(UserContext.getUserName());
        borrow.setUpdateBy(UserContext.getUserName());
        borrow.setUpdateTime(now);
        updateById(borrow);

        if (license != null && !Integer.valueOf(1).equals(license.getDeleted())) {
            license.setStatus(OaBorrowConstants.RESOURCE_AVAILABLE);
            license.setUpdateBy(UserContext.getUserName());
            license.setUpdateTime(now);
            licenseMapper.updateById(license);
        }

        insertHandoverLog(borrow, OaBorrowConstants.HANDOVER_RETURN, remark, attachmentUrl, now);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean remind(Long id, String remark) {
        OaLicenseBorrow borrow = requireBorrow(id);
        OaCustodyBorrowSupport.assertBorrowedOrOverdue(borrow.getStatus(), "证照借用申请", "催还");
        insertReminder(borrow, OaBorrowConstants.REMINDER_MANUAL,
                StringUtils.hasText(remark) ? remark : "请尽快归还借出的证照");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int scanAndRemindOverdue() {
        LocalDateTime now = LocalDateTime.now();
        List<OaLicenseBorrow> list = list(new LambdaQueryWrapper<OaLicenseBorrow>()
                .eq(OaLicenseBorrow::getStatus, OaBorrowConstants.STATUS_BORROWED)
                .eq(OaLicenseBorrow::getDeleted, "0")
                .lt(OaLicenseBorrow::getExpectedReturnTime, now));
        int handled = 0;
        for (OaLicenseBorrow borrow : list) {
            boolean hasAutoReminder = OaCustodyBorrowSupport.hasAutoReminder(
                    reminderLogMapper, OaBorrowConstants.BUSINESS_TYPE_LICENSE, borrow.getId());
            borrow.setStatus(OaBorrowConstants.STATUS_OVERDUE);
            borrow.setUpdateBy("overdue-scan");
            borrow.setUpdateTime(now);
            updateById(borrow);
            if (!hasAutoReminder) {
                insertReminder(borrow, OaBorrowConstants.REMINDER_AUTO,
                        "证照借用已超过预计归还时间，请尽快归还：" + borrow.getLicenseName());
            }
            handled++;
        }
        return handled;
    }

    private void normalizeAndValidate(OaLicenseBorrow borrow) {
        if (borrow == null) {
            throw new IllegalArgumentException("证照借用申请不能为空");
        }
        if (borrow.getLicenseId() == null) {
            throw new IllegalArgumentException("请选择证照");
        }
        if (!StringUtils.hasText(borrow.getPurpose())) {
            throw new IllegalArgumentException("借用用途不能为空");
        }
        if (borrow.getExpectedReturnTime() == null) {
            throw new IllegalArgumentException("预计归还时间不能为空");
        }
        borrow.setAttachmentUrl(OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(borrow.getAttachmentUrl(), "证照借用附件"));
    }

    private void assertNoReservationConflict(Long currentId, Long licenseId, LocalDateTime expectedBorrowTime, LocalDateTime expectedReturnTime) {
        long count = baseMapper.countReservationConflict(
                currentId, licenseId, OaCustodyBorrowSupport.ACTIVE_RESERVATION_STATUSES,
                expectedBorrowTime, expectedReturnTime);
        if (count > 0L) {
            throw new IllegalArgumentException("所选证照在预计借用时间段内已有占用");
        }
    }

    private OaLicenseBorrow requireBorrow(Long id) {
        OaLicenseBorrow borrow = getById(id);
        if (borrow == null || !Integer.valueOf(0).equals(borrow.getDeleted())) {
            throw new IllegalArgumentException("证照借用申请不存在");
        }
        return borrow;
    }

    private OaLicense requireAvailableLicense(Long licenseId, boolean strictAvailable) {
        OaLicense license = licenseMapper.selectById(licenseId);
        if (license == null) {
            throw new IllegalArgumentException("证照不存在");
        }
        OaCustodyBorrowSupport.assertResourceAvailable(license.getDeleted(), license.getStatus(), "证照", strictAvailable);
        return license;
    }

    private void compensateUserSnapshot(OaLicenseBorrow borrow) {
        if (borrow.getTenantId() == null) {
            borrow.setTenantId(OaCustodyBorrowSupport.resolveTenantId());
        }
        if (borrow.getUserId() == null) {
            borrow.setUserId(UserContext.getUserId());
        }
        if (!StringUtils.hasText(borrow.getUserName())) {
            borrow.setUserName(UserContext.getUserName());
        }
        if (borrow.getDeptId() == null) {
            borrow.setDeptId(UserContext.getDeptId());
        }
        if (!StringUtils.hasText(borrow.getDeptName())) {
            borrow.setDeptName(UserContext.getDeptName());
        }
    }

    private void insertHandoverLog(OaLicenseBorrow borrow, String actionType, String remark, String attachmentUrl, LocalDateTime now) {
        OaLicenseHandoverLog handoverLog = new OaLicenseHandoverLog();
        handoverLog.setTenantId(borrow.getTenantId());
        handoverLog.setBorrowId(borrow.getId());
        handoverLog.setLicenseId(borrow.getLicenseId());
        handoverLog.setActionType(actionType);
        handoverLog.setOperatorId(UserContext.getUserId());
        handoverLog.setOperatorName(UserContext.getUserName());
        handoverLog.setActionTime(now);
        handoverLog.setRemark(remark);
        handoverLog.setAttachmentUrl(OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(attachmentUrl, "证照交接附件"));
        handoverLog.setCreateBy(UserContext.getUserName());
        handoverLog.setCreateTime(now);
        handoverLogMapper.insert(handoverLog);
    }

    private void insertReminder(OaLicenseBorrow borrow, String reminderType, String content) {
        OaLicense license = licenseMapper.selectById(borrow.getLicenseId());
        Long keeperId = license == null ? null : license.getKeeperId();
        OaCustodyBorrowSupport.recordReminderAndNotify(
                reminderLogMapper,
                sysNoticeService,
                borrow.getTenantId(),
                OaBorrowConstants.BUSINESS_TYPE_LICENSE,
                borrow.getId(),
                borrow.getLicenseId(),
                borrow.getLicenseName(),
                borrow.getUserId(),
                borrow.getUserName(),
                keeperId,
                reminderType,
                content,
                "证照归还提醒",
                "证照逾期提醒");
    }
}
