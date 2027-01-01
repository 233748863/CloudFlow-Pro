package com.cloudflow.oa.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA 现代协作知识空间实体。
 */
@Data
@TableName("oa_kb_space")
public class OaKbSpace implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long spaceId;

    private Long tenantId;

    private String spaceKey;

    private String spaceName;

    private String icon;

    private String description;

    private String visibilityMode;

    private Long ownerId;

    private String ownerName;

    private Integer sortNo;

    private String status;

    private Integer deleted;

    @Version
    private Integer version;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
