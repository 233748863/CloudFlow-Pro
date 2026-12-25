package com.cloudflow.oa.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 月度报销/付款统计视图对象
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MonthlyAmountStatVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @JsonProperty("dept_name")
    private String deptName;

    @JsonProperty("category")
    private String category;

    @JsonProperty("total_amount")
    private BigDecimal totalAmount;

    @JsonProperty("claim_count")
    private Integer claimCount;

    @JsonProperty("payment_count")
    private Integer paymentCount;

    public static MonthlyAmountStatVO ofExpenseByDept(String deptName, BigDecimal totalAmount, Integer claimCount) {
        MonthlyAmountStatVO vo = new MonthlyAmountStatVO();
        vo.setDeptName(deptName);
        vo.setTotalAmount(totalAmount);
        vo.setClaimCount(claimCount);
        return vo;
    }

    public static MonthlyAmountStatVO ofExpenseByCategory(String category, BigDecimal totalAmount, Integer claimCount) {
        MonthlyAmountStatVO vo = new MonthlyAmountStatVO();
        vo.setCategory(category);
        vo.setTotalAmount(totalAmount);
        vo.setClaimCount(claimCount);
        return vo;
    }

    public static MonthlyAmountStatVO ofPaymentByDept(String deptName, BigDecimal totalAmount, Integer paymentCount) {
        MonthlyAmountStatVO vo = new MonthlyAmountStatVO();
        vo.setDeptName(deptName);
        vo.setTotalAmount(totalAmount);
        vo.setPaymentCount(paymentCount);
        return vo;
    }
}
