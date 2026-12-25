package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.hr.domain.dto.benefit.HrPointTransactionQueryDTO;
import com.cloudflow.hr.domain.entity.HrPointAccount;
import com.cloudflow.hr.domain.entity.HrPointTransaction;
import com.cloudflow.hr.domain.vo.benefit.HrPointAccountVO;
import com.cloudflow.hr.domain.vo.benefit.HrPointTransactionVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrPointAccountMapper;
import com.cloudflow.hr.mapper.HrPointTransactionMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.IHrPointAccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrPointAccountServiceImpl implements IHrPointAccountService {

    private final HrPointAccountMapper accountMapper;
    private final HrPointTransactionMapper transactionMapper;
    private final HrDomainGuardService guardService;
    private final HrEssSupport essSupport;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrPointAccount findOrCreateAccount(Long employeeId) {
        QueryWrapper<HrPointAccount> qw = new QueryWrapper<>();
        qw.eq("tenant_id", guardService.currentTenantId()).eq("employee_id", employeeId).eq("deleted", 0);
        HrPointAccount account = accountMapper.selectOne(qw);
        if (account != null) {
            return account;
        }
        account = new HrPointAccount();
        account.setTenantId(guardService.currentTenantId());
        account.setEmployeeId(employeeId);
        account.setAvailablePoints(0);
        account.setTotalEarned(0);
        account.setTotalSpent(0);
        account.setFrozenPoints(0);
        account.setLastActiveAt(LocalDateTime.now());
        account.setDeleted(0);
        account.setCreateBy(guardService.currentUserName());
        account.setUpdateBy(guardService.currentUserName());
        accountMapper.insert(account);
        return account;
    }

    @Override
    public HrPointAccountVO getMyAccount() {
        return getEmployeeAccount(essSupport.currentEmployeeId());
    }

    @Override
    public HrPointAccountVO getEmployeeAccount(Long employeeId) {
        QueryWrapper<HrPointAccount> qw = new QueryWrapper<>();
        qw.eq("tenant_id", guardService.currentTenantId()).eq("employee_id", employeeId).eq("deleted", 0);
        HrPointAccount account = accountMapper.selectOne(qw);
        if (account == null) {
            account = findOrCreateAccount(employeeId);
        }
        return objectMapper.convertValue(account, HrPointAccountVO.class);
    }

    @Override
    public PageResult<HrPointTransactionVO> listTransactions(Long accountId, HrPointTransactionQueryDTO query) {
        int pageNum = query != null && query.getPageNum() != null && query.getPageNum() > 0 ? query.getPageNum() : 1;
        int pageSize = query != null && query.getPageSize() != null && query.getPageSize() > 0 ? Math.min(query.getPageSize(), 200) : 20;
        IPage<HrPointTransaction> page = transactionMapper.selectTransactionPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                accountId,
                query == null ? null : query.getDirection(),
                query == null ? null : query.getBizType(),
                query == null ? null : query.getOccurredFrom(),
                query == null ? null : query.getOccurredTo());
        List<HrPointTransactionVO> items = page.getRecords().stream()
                .map(row -> objectMapper.convertValue(row, HrPointTransactionVO.class))
                .toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long credit(Long accountId, Integer points, String sourceType, Long sourceId, String remark) {
        if (points == null || points <= 0) {
            throw new HrBusinessException("INVALID_POINTS", "积分必须为正数");
        }
        TransactionClaim claim = claimTransaction(accountId, points, "IN", sourceType, sourceId, remark);
        if (claim.existing()) {
            return claim.transactionId();
        }
        int rows = accountMapper.credit(accountId, guardService.currentTenantId(), points);
        if (rows == 0) {
            throw new HrBusinessException("ACCOUNT_NOT_FOUND", "积分账户不存在：" + accountId);
        }
        completeTransaction(accountId, claim.transactionId());
        return claim.transactionId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long debit(Long accountId, Integer points, String sourceType, Long sourceId, String remark) {
        if (points == null || points <= 0) {
            throw new HrBusinessException("INVALID_POINTS", "积分必须为正数");
        }
        TransactionClaim claim = claimTransaction(accountId, points, "OUT", sourceType, sourceId, remark);
        if (claim.existing()) {
            return claim.transactionId();
        }
        int rows = accountMapper.debit(accountId, guardService.currentTenantId(), points);
        if (rows == 0) {
            throw new HrBusinessException("INSUFFICIENT_POINTS", "积分余额不足或账户不存在");
        }
        completeTransaction(accountId, claim.transactionId());
        return claim.transactionId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long freeze(Long accountId, Integer points, String sourceType, Long sourceId, String remark) {
        if (points == null || points <= 0) {
            throw new HrBusinessException("INVALID_POINTS", "积分必须为正数");
        }
        TransactionClaim claim = claimTransaction(accountId, points, "FROZEN", sourceType, sourceId, remark);
        if (claim.existing()) {
            return claim.transactionId();
        }
        int rows = accountMapper.freeze(accountId, guardService.currentTenantId(), points);
        if (rows == 0) {
            throw new HrBusinessException("INSUFFICIENT_POINTS", "积分余额不足无法冻结");
        }
        completeTransaction(accountId, claim.transactionId());
        return claim.transactionId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long unfreeze(Long accountId, Integer points, String sourceType, Long sourceId, String remark) {
        if (points == null || points <= 0) {
            throw new HrBusinessException("INVALID_POINTS", "积分必须为正数");
        }
        TransactionClaim claim = claimTransaction(accountId, points, "UNFROZEN", sourceType, sourceId, remark);
        if (claim.existing()) {
            return claim.transactionId();
        }
        int rows = accountMapper.unfreeze(accountId, guardService.currentTenantId(), points);
        if (rows == 0) {
            throw new HrBusinessException("INSUFFICIENT_FROZEN_POINTS", "冻结积分不足无法解冻");
        }
        completeTransaction(accountId, claim.transactionId());
        return claim.transactionId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long manualAdjust(Long employeeId, Integer points, String direction, String remark) {
        HrPointAccount account = findOrCreateAccount(employeeId);
        if ("IN".equalsIgnoreCase(direction)) {
            return credit(account.getId(), points, "MANUAL_ADJUST", null, remark);
        }
        if ("OUT".equalsIgnoreCase(direction)) {
            return debit(account.getId(), points, "MANUAL_ADJUST", null, remark);
        }
        throw new HrBusinessException("INVALID_DIRECTION", "方向必须为 IN 或 OUT");
    }

    private TransactionClaim claimTransaction(Long accountId,
                                              Integer points,
                                              String direction,
                                              String sourceType,
                                              Long sourceId,
                                              String remark) {
        Long existingId = findExistingTransactionId(sourceType, sourceId, direction);
        if (existingId != null) {
            return new TransactionClaim(existingId, true);
        }
        HrPointAccount latest = selectCurrentTenantAccount(accountId);
        if (latest == null) {
            throw new HrBusinessException("ACCOUNT_NOT_FOUND", "积分账户不存在：" + accountId);
        }
        HrPointTransaction txn = new HrPointTransaction();
        txn.setTenantId(guardService.currentTenantId());
        txn.setAccountId(accountId);
        txn.setEmployeeId(latest.getEmployeeId());
        txn.setTxnNo("PT-" + System.currentTimeMillis() + "-" + accountId + "-" + System.nanoTime());
        txn.setDirection(direction);
        txn.setSourceType(sourceType);
        txn.setSourceId(sourceId);
        txn.setPoints(points);
        txn.setBalanceAfter(latest.getAvailablePoints());
        txn.setRemark(remark);
        txn.setDeleted(0);
        txn.setCreateBy(guardService.currentUserName());
        txn.setUpdateBy(guardService.currentUserName());
        try {
            transactionMapper.insert(txn);
            return new TransactionClaim(txn.getId(), false);
        } catch (DuplicateKeyException ex) {
            existingId = findExistingTransactionId(sourceType, sourceId, direction);
            if (existingId != null) {
                return new TransactionClaim(existingId, true);
            }
            throw ex;
        }
    }

    private void completeTransaction(Long accountId, Long transactionId) {
        HrPointAccount latest = selectCurrentTenantAccount(accountId);
        if (latest == null) {
            throw new HrBusinessException("ACCOUNT_NOT_FOUND", "积分账户不存在：" + accountId);
        }
        UpdateWrapper<HrPointTransaction> uw = new UpdateWrapper<>();
        uw.eq("id", transactionId)
                .eq("tenant_id", guardService.currentTenantId())
                .set("balance_after", latest.getAvailablePoints())
                .set("update_by", guardService.currentUserName())
                .set("update_time", LocalDateTime.now());
        transactionMapper.update(null, uw);
    }

    private Long findExistingTransactionId(String sourceType, Long sourceId, String direction) {
        if (!StringUtils.hasText(sourceType) || sourceId == null || !StringUtils.hasText(direction)) {
            return null;
        }
        return transactionMapper.selectExistingIdBySource(
                guardService.currentTenantId(), sourceType, sourceId, direction);
    }

    private HrPointAccount selectCurrentTenantAccount(Long accountId) {
        QueryWrapper<HrPointAccount> qw = new QueryWrapper<>();
        qw.eq("id", accountId)
                .eq("tenant_id", guardService.currentTenantId())
                .eq("deleted", 0);
        return accountMapper.selectOne(qw);
    }

    private record TransactionClaim(Long transactionId, boolean existing) {
    }
}
