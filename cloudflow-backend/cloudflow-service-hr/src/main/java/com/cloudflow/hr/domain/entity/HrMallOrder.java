package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.cloudflow.common.encrypt.annotation.EncryptField;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_mall_order")
public class HrMallOrder implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String orderNo;

    private Long employeeId;

    private Integer totalPoints;

    private String receiverName;

    @EncryptField
    private String receiverPhone;

    @EncryptField
    private String receiverAddress;

    private String expressNo;

    private String expressCompany;

    private String status;

    private String processInstanceId;

    private LocalDateTime shippedAt;

    private LocalDateTime completedAt;

    private String remark;

    private String cancelReason;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;
}
