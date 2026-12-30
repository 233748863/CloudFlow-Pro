package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.vo.ExpenseClaimVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 报销申请Mapper接口
 */
@Mapper
public interface BizExpenseClaimMapper extends BaseMapper<BizExpenseClaim> {

    BizExpenseClaim lockClaim(@Param("id") Long id, @Param("tenantId") Long tenantId);

    IPage<BizExpenseClaim> selectPageByDataScope(Page<BizExpenseClaim> page,
                                                 @Param("status") String status,
                                                 @Param("category") String category,
                                                 @Param("userId") Long userId,
                                                 @Param("dataScope") DataScope dataScope);

    List<BizExpenseClaim> selectListByDataScope(@Param("status") String status,
                                                @Param("category") String category,
                                                @Param("userId") Long userId,
                                                @Param("dataScope") DataScope dataScope);

    /**
     * 查询报销申请详情（含明细）
     */
    ExpenseClaimVO selectClaimWithItems(@Param("id") Long id,
                                        @Param("dataScope") DataScope dataScope);

    /**
     * 获取今日报销单号最大序号
     */
    Integer getTodayMaxSeq();

    /**
     * 按部门统计月度报销费用
     */
    List<Map<String, Object>> selectMonthlyExpenseByDept(@Param("month") String month);

    /**
     * 按类别统计月度报销费用
     */
    List<Map<String, Object>> selectMonthlyExpenseByCategory(@Param("month") String month);

    int softDeleteByTenant(@Param("id") Long id,
                           @Param("tenantId") Long tenantId,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    int bindInstance(@Param("id") Long id,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateTime") LocalDateTime updateTime);

    int updateStatusByInstance(@Param("id") Long id,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    int updateInvoiceStatus(@Param("id") Long id,
                            @Param("invoiceStatus") String invoiceStatus,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);

    int cancelForOffboard(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("cancellableStatuses") Collection<String> cancellableStatuses,
                          @Param("targetStatus") String targetStatus,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countBlockingByUserId(@Param("userId") Long userId,
                               @Param("statuses") Collection<String> statuses);
}
