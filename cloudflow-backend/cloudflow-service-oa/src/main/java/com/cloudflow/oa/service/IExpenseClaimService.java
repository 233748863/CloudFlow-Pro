package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizExpenseItem;
import com.cloudflow.oa.domain.vo.ExpenseClaimVO;
import com.cloudflow.oa.domain.vo.MonthlyAmountStatVO;

import java.util.List;

/**
 * 报销申请Service接口
 */
public interface IExpenseClaimService extends IService<BizExpenseClaim> {

    /**
     * 分页查询报销申请列表
     */
    Page<BizExpenseClaim> queryPage(Integer pageNum, Integer pageSize, String status, String category, Long userId);

    /**
     * 查询报销申请导出列表
     */
    List<BizExpenseClaim> listForExport(String status, String category, Long userId);

    /**
     * 查询报销申请详情（含明细）
     */
    ExpenseClaimVO getClaimWithItems(Long id);

    /**
     * 生成报销单号
     */
    String generateClaimNo();

    /**
     * 创建报销申请（含明细）
     */
    boolean createClaim(BizExpenseClaim claim, List<BizExpenseItem> items);

    /**
     * 更新报销申请（含明细）
     */
    boolean updateClaim(BizExpenseClaim claim, List<BizExpenseItem> items);

    /**
     * 删除报销申请
     */
    boolean deleteClaims(Long[] ids);

    /**
     * 提交报销申请（启动工作流）
     */
    boolean submitClaim(Long id);

    /**
     * 确认报销完成打款。
     */
    boolean confirmPaid(Long id);

    /**
     * 车辆费用转报销单
     */
    boolean convertVehicleExpenseToClaim(List<Long> vehicleExpenseIds, Long userId);

    /**
     * 按部门统计月度报销费用
     */
    List<MonthlyAmountStatVO> getMonthlyExpenseByDept(String month);

    /**
     * 按类别统计月度报销费用
     */
    List<MonthlyAmountStatVO> getMonthlyExpenseByCategory(String month);
}
