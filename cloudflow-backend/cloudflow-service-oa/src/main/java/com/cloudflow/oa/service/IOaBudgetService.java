package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.oa.domain.OaBudgetAdjustment;
import com.cloudflow.oa.domain.OaBudgetLedger;
import com.cloudflow.oa.domain.OaBudgetLine;
import com.cloudflow.oa.domain.OaBudgetPlan;
import com.cloudflow.oa.domain.OaBudgetSubject;
import com.cloudflow.oa.domain.vo.BudgetExecutionSummaryVO;
import com.cloudflow.oa.domain.vo.BudgetPlanVO;
import java.util.List;

public interface IOaBudgetService extends IService<OaBudgetPlan> {

    PageResult<BudgetPlanVO> queryBudgetPage(OaBudgetPlan query, PageQuery pageQuery);

    PageResult<OaBudgetSubject> querySubjectPage(OaBudgetSubject query, PageQuery pageQuery);

    PageResult<OaBudgetAdjustment> queryAdjustmentPage(OaBudgetAdjustment query, PageQuery pageQuery);

    boolean createBudget(OaBudgetPlan budgetPlan, List<OaBudgetLine> lines);

    boolean updateBudget(OaBudgetPlan budgetPlan, List<OaBudgetLine> lines);

    BudgetPlanVO getBudgetDetail(Long budgetId);

    boolean createSubject(OaBudgetSubject subject);

    boolean updateSubject(OaBudgetSubject subject);

    boolean createAdjustment(OaBudgetAdjustment adjustment);

    boolean submitBudget(Long budgetId);

    boolean submitAdjustment(Long adjustmentId);

    PageResult<OaBudgetLedger> queryLedgerPage(OaBudgetLedger query, PageQuery pageQuery);

    BudgetExecutionSummaryVO getExecutionSummary(Long budgetId, String subjectCode);

    void reserveBudget(String businessType, Long businessId, String businessNo,
                       Long deptId, String deptName, Long projectId, String projectName,
                       String subjectCode, String subjectName, java.math.BigDecimal amount, String remark);

    /**
     * OA-P0-2 预占预算并在命中 BLOCK 阈值时返回超额信息而非抛异常,
     * 让上层流程动态追加 CFO 特批节点。
     */
    BudgetReserveResult reserveBudgetWithFallback(String businessType, Long businessId, String businessNo,
                                                  Long deptId, String deptName, Long projectId, String projectName,
                                                  String subjectCode, String subjectName,
                                                  java.math.BigDecimal amount, String remark);

    void releaseBudget(String businessType, Long businessId, String businessNo,
                       Long deptId, String deptName, Long projectId, String projectName,
                       String subjectCode, String subjectName, java.math.BigDecimal amount, String remark);

    void writeoffBudget(String businessType, Long businessId, String businessNo,
                        Long deptId, String deptName, Long projectId, String projectName,
                        String subjectCode, String subjectName, java.math.BigDecimal amount, String remark);

    /**
     * 超预算特批通过后的强制核销：允许在未预占或超额场景下将实耗计入 actual_amount 并保留真实超支负余额。
     */
    void writeoffBudgetAllowOverrun(String businessType, Long businessId, String businessNo,
                                    Long deptId, String deptName, Long projectId, String projectName,
                                    String subjectCode, String subjectName, java.math.BigDecimal amount, String remark);
}
