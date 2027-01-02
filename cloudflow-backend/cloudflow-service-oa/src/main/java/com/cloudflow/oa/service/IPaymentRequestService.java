package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.vo.MonthlyAmountStatVO;

import java.util.List;

/**
 * 付款申请Service接口
 */
public interface IPaymentRequestService extends IService<BizPaymentRequest> {

    /** 按列表相同的数据范围读取付款申请。 */
    BizPaymentRequest getAccessiblePayment(Long id);

    /**
     * 分页查询付款申请列表
     */
    Page<BizPaymentRequest> queryPage(Integer pageNum, Integer pageSize, String status, String paymentType, Long userId);

    /**
     * 查询付款申请导出列表
     */
    List<BizPaymentRequest> listForExport(String status, String paymentType, Long userId);

    /**
     * 生成付款单号
     */
    String generatePaymentNo();

    /**
     * 创建付款申请
     */
    boolean createPayment(BizPaymentRequest payment);

    /**
     * 更新付款申请
     */
    boolean updatePayment(BizPaymentRequest payment);

    /**
     * 安全软删除付款申请（校验租户、归属/管理员权限及草稿/驳回状态，并释放已预占预算）
     */
    boolean removePayments(List<Long> ids);

    /**
     * 提交付款申请（启动工作流）
     */
    boolean submitPayment(Long id);

    /**
     * 确认已付款。
     */
    boolean confirmPaid(Long id);

    /**
     * 确认已付款（支持登记银行打款回单流水号与回单凭证附件）。
     */
    default boolean confirmPaid(Long id, com.cloudflow.oa.domain.dto.PaymentConfirmPaidRequest request) {
        return confirmPaid(id);
    }

    /**
     * 按部门统计月度付款费用
     */
    List<MonthlyAmountStatVO> getMonthlyPaymentByDept(String month);
}
