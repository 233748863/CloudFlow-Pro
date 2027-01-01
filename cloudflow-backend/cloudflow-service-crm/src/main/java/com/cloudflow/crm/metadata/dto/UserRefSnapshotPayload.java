package com.cloudflow.crm.metadata.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * USER_REF 类型自定义字段在 value_json 中的强类型快照结构。
 */
@Data
public class UserRefSnapshotPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    private String userName;
}
