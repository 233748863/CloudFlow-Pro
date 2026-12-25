package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.BizExpenseClaim;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 报销申请视图对象
 */
@Data
public class ExpenseClaimVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String instanceId;
    private Long userId;
    private String userName;
    private String claimNo;
    private String category;
    private BigDecimal totalAmount;
    private String description;
    private String status;
    private Long deptId;
    private String deptName;
    private Long projectId;
    private String projectName;
    private Long customerId;
    private String customerName;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    private String invoiceStatus;
    private Integer exceededStandard;
    private BigDecimal exceededAmount;
    private String exceededDetail;
    private Integer budgetExceeded;
    private BigDecimal budgetExceededAmount;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private List<ExpenseItemVO> items;

    public static ExpenseClaimVO from(BizExpenseClaim entity) {
        if (entity == null) {
            return null;
        }
        ExpenseClaimVO vo = new ExpenseClaimVO();
        BeanUtils.copyProperties(entity, vo, "items");
        if (entity.getItems() != null) {
            vo.setItems(entity.getItems().stream().map(ExpenseItemVO::from).toList());
        }
        return vo;
    }
}
