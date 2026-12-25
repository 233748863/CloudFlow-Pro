package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_position")
public class HrPosition implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String positionCode;

    private String positionName;

    private Long familyId;

    private Long levelId;

    private Long postId;

    private String jobDescription;

    private String requirements;

    private Integer status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;
}
