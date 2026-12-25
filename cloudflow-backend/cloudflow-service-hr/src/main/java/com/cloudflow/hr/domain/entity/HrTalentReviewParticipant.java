package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_talent_review_participant")
public class HrTalentReviewParticipant implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long reviewId;

    private Long employeeId;

    private BigDecimal performanceScore;

    private String performanceBand;

    private Integer potentialScore;

    private String potentialBand;

    private Integer gridCell;

    private String calibrationNotes;

    private String developActionSummary;

    private Long decidedBy;

    private LocalDateTime decidedAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String createBy;

    private String updateBy;

    private Integer deleted;
}
